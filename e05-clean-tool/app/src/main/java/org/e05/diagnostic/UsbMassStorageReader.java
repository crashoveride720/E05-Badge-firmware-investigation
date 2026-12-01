package org.e05.diagnostic;

import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbEndpoint;
import android.hardware.usb.UsbInterface;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Read-only USB Mass Storage Bulk-Only Transport reader and small FAT volume parser.
 * Sends only SCSI INQUIRY, TEST UNIT READY, READ CAPACITY(10), and READ(10).
 * No SCSI write or filesystem mutation commands are implemented.
 */
public final class UsbMassStorageReader {
    public static final class FileEntry {
        public final String path;
        public final byte[] data;
        public final String sha256;
        FileEntry(String path, byte[] data) throws Exception {
            this.path = path;
            this.data = data;
            this.sha256 = hex(MessageDigest.getInstance("SHA-256").digest(data));
        }
    }

    public static final class Result {
        public final String deviceDescription;
        public final int sectorSize;
        public final long sectorCount;
        public final List<FileEntry> files;
        Result(String description, int sectorSize, long sectorCount, List<FileEntry> files) {
            this.deviceDescription = description;
            this.sectorSize = sectorSize;
            this.sectorCount = sectorCount;
            this.files = Collections.unmodifiableList(files);
        }
    }

    private final UsbDeviceConnection connection;
    private final UsbEndpoint bulkIn;
    private final UsbEndpoint bulkOut;
    private int tag = 1;
    private static final int MAX_VOLUME_BYTES = 32 * 1024 * 1024;
    private static final int MAX_FILES = 1000;

    private UsbMassStorageReader(UsbDeviceConnection c, UsbEndpoint in, UsbEndpoint out) {
        connection = c; bulkIn = in; bulkOut = out;
    }

    public static boolean isMassStorage(UsbDevice d) {
        for (int i = 0; i < d.getInterfaceCount(); i++) {
            UsbInterface intf = d.getInterface(i);
            if (intf.getInterfaceClass() == 8 && intf.getInterfaceSubclass() == 6
                    && (intf.getInterfaceProtocol() == 0x50 || intf.getInterfaceProtocol() == 0x00)) return true;
        }
        return false;
    }

    public static Result read(UsbDevice device, UsbDeviceConnection connection) throws Exception {
        UsbMassStorageReader reader = null;
        UsbInterface claimed = null;
        try {
            for (int i = 0; i < device.getInterfaceCount(); i++) {
                UsbInterface intf = device.getInterface(i);
                if (intf.getInterfaceClass() != 8 || intf.getInterfaceSubclass() != 6) continue;
                UsbEndpoint in = null, out = null;
                for (int j = 0; j < intf.getEndpointCount(); j++) {
                    UsbEndpoint ep = intf.getEndpoint(j);
                    if (ep.getType() == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                        if (ep.getDirection() == UsbConstants.USB_DIR_IN) in = ep;
                        else out = ep;
                    }
                }
                if (in != null && out != null) {
                    if (!connection.claimInterface(intf, true)) throw new IllegalStateException("Could not claim USB mass-storage interface.");
                    claimed = intf;
                    reader = new UsbMassStorageReader(connection, in, out);
                    break;
                }
            }
            if (reader == null) throw new IllegalStateException("No USB Mass Storage Bulk-Only interface found.");
            reader.command(new byte[]{0x00,0,0,0,0,0}, 0); // TEST UNIT READY
            byte[] cap = reader.command(new byte[]{0x25,0,0,0,0,0,0,0,0,0}, 8);
            long lastLba = u32(cap, 0);
            long blockSize = u32(cap, 4);
            if (blockSize < 512 || blockSize > 4096 || lastLba < 1) throw new IllegalStateException("Unsupported USB media geometry: " + blockSize + " byte sectors.");
            long sectors = lastLba + 1;
            long bytes = sectors * blockSize;
            if (bytes > MAX_VOLUME_BYTES) throw new IllegalStateException("Volume is " + bytes + " bytes; safety limit is " + MAX_VOLUME_BYTES + ".");
            byte[] image = new byte[(int) bytes];
            int blocksPerRead = Math.max(1, Math.min(16, (int)(32768 / blockSize)));
            long lba = 0;
            while (lba < sectors) {
                int count = (int)Math.min(blocksPerRead, sectors - lba);
                byte[] part = reader.command(read10((int)lba, count), count * (int)blockSize);
                System.arraycopy(part, 0, image, (int)(lba * blockSize), part.length);
                lba += count;
            }
            List<FileEntry> files = FatVolume.extract(image, (int)blockSize);
            return new Result("USB Mass Storage (" + device.getVendorId() + ":" + device.getProductId() + ")", (int)blockSize, sectors, files);
        } finally {
            if (claimed != null) {
                try { connection.releaseInterface(claimed); } catch (Exception ignored) {}
            }
        }
    }

    private static byte[] read10(int lba, int blocks) {
        byte[] c = new byte[10]; c[0] = 0x28;
        c[2] = (byte)(lba >>> 24); c[3] = (byte)(lba >>> 16); c[4] = (byte)(lba >>> 8); c[5] = (byte)lba;
        c[7] = (byte)(blocks >>> 8); c[8] = (byte)blocks;
        return c;
    }

    private byte[] command(byte[] cdb, int expected) throws Exception {
        int currentTag = tag++;
        byte[] cbw = new byte[31];
        put32(cbw, 0, 0x43425355);
        put32(cbw, 4, currentTag);
        put32(cbw, 8, expected);
        cbw[12] = (byte)(expected > 0 ? 0x80 : 0x00);
        cbw[13] = 0;
        cbw[14] = (byte)cdb.length;
        System.arraycopy(cdb, 0, cbw, 15, cdb.length);
        int sent = connection.bulkTransfer(bulkOut, cbw, cbw.length, 5000);
        if (sent != cbw.length) throw new IllegalStateException("USB command transfer failed (" + sent + "/31).");
        byte[] data = new byte[expected];
        int offset = 0;
        while (offset < expected) {
            int n = connection.bulkTransfer(bulkIn, data, offset, expected - offset, 7000);
            if (n < 0) throw new IllegalStateException("USB data read failed at " + offset + " of " + expected + " bytes.");
            if (n == 0) throw new IllegalStateException("USB data phase stalled at " + offset + " of " + expected + " bytes.");
            offset += n;
        }
        byte[] csw = new byte[13];
        int got = connection.bulkTransfer(bulkIn, csw, csw.length, 5000);
        if (got != 13) throw new IllegalStateException("USB command status phase incomplete (" + got + "/13).");
        if (u32(csw, 0) != 0x53425355L || u32(csw, 4) != (currentTag & 0xffffffffL))
            throw new IllegalStateException("Invalid USB Mass Storage status wrapper.");
        if (csw[12] != 0) throw new IllegalStateException("Badge rejected SCSI command 0x" + String.format(Locale.US, "%02X", cdb[0]) + ".");
        return data;
    }

    private static void put32(byte[] b, int o, long v) {
        b[o]=(byte)v; b[o+1]=(byte)(v>>>8); b[o+2]=(byte)(v>>>16); b[o+3]=(byte)(v>>>24);
    }
    private static long u32(byte[] b, int o) {
        return ((long)b[o]&255) | (((long)b[o+1]&255)<<8) | (((long)b[o+2]&255)<<16) | (((long)b[o+3]&255)<<24);
    }
    private static int u16(byte[] b, int o) { return (b[o]&255) | ((b[o+1]&255)<<8); }\n    private static long u32be(byte[] b, int o) { return (((long)b[o]&255)<<24) | (((long)b[o+1]&255)<<16) | (((long)b[o+2]&255)<<8) | ((long)b[o+3]&255); }
    private static String hex(byte[] b) {
        StringBuilder s=new StringBuilder(); for(byte v:b) s.append(String.format(Locale.US,"%02x",v&255)); return s.toString();
    }

    private static final class FatVolume {
        final byte[] disk;
        final int sectorSize, volumeStart, sectorsPerCluster, reserved, fatCount, fatSize, rootEntries, rootCluster, fatType, rootDirSectors, dataStart;
        final List<FileEntry> files = new ArrayList<>();
        FatVolume(byte[] disk, int sectorSize, int start) {
            this.disk=disk; this.sectorSize=sectorSize; this.volumeStart=start;
            int bps=u16(disk,start+11);
            if (bps != sectorSize) throw new IllegalStateException("FAT bytes-per-sector does not match USB sector size.");
            sectorsPerCluster=disk[start+13]&255; reserved=u16(disk,start+14); fatCount=disk[start+16]&255;
            rootEntries=u16(disk,start+17);
            int total=u16(disk,start+19); if(total==0) total=(int)u32(disk,start+32);
            int fs=u16(disk,start+22); if(fs==0) fs=(int)u32(disk,start+36);
            rootCluster=(int)u32(disk,start+44);
            if(sectorsPerCluster==0 || reserved==0 || fatCount==0 || fs==0) throw new IllegalStateException("Invalid FAT boot sector.");
            fatSize=fs; rootDirSectors=((rootEntries*32)+(sectorSize-1))/sectorSize;
            int dataSectors=total-(reserved+fatCount*fatSize+rootDirSectors);
            int clusters=dataSectors/sectorsPerCluster;
            fatType=clusters<4085?12:(clusters<65525?16:32);
            dataStart=volumeStart+(reserved+fatCount*fatSize+rootDirSectors)*sectorSize;
        }
        static List<FileEntry> extract(byte[] image,int sectorSize) throws Exception {
            int start=0;
            if (!(image[510]==0x55 && image[511]==(byte)0xaa)) throw new IllegalStateException("USB volume has no recognized FAT boot sector or MBR.");
            if (u16(image,11)!=sectorSize) {
                boolean found=false;
                for(int p=0;p<4;p++) {
                    int e=446+p*16; long lba=u32(image,e+8);
                    if(lba>0 && lba*sectorSize+sectorSize<=image.length && image[(int)lba*sectorSize+510]==0x55 && image[(int)lba*sectorSize+511]==(byte)0xaa) {
                        start=(int)(lba*sectorSize); found=true; break;
                    }
                }
                if(!found) throw new IllegalStateException("No FAT partition found in the USB volume.");
            }
            FatVolume v=new FatVolume(image,sectorSize,start);
            if(v.fatType==32) v.walkClusterDir(v.rootCluster,"",0);
            else v.walkFixedRoot();
            return v.files;
        }
        int fatOffset(){return volumeStart+reserved*sectorSize;}
        int clusterOffset(int cluster){return dataStart+(cluster-2)*sectorsPerCluster*sectorSize;}
        int nextCluster(int c) {
            int off;
            if(fatType==12){int p=fatOffset()+c+c/2; int x=u16(disk,p); return (c&1)==0?(x&0xfff):(x>>>4);}
            if(fatType==16){off=fatOffset()+c*2; return u16(disk,off);}
            off=fatOffset()+c*4; return (int)(u32(disk,off)&0x0fffffff);
        }
        boolean endCluster(int c){return fatType==12?c>=0xff8:(fatType==16?c>=0xfff8:c>=0x0ffffff8);}
        byte[] clusterChain(int first,int maxBytes) {
            ByteArrayOutputStream out=new ByteArrayOutputStream(); int c=first, guard=0;
            while(c>=2 && !endCluster(c) && guard++<10000) {
                int off=clusterOffset(c), len=sectorsPerCluster*sectorSize;
                if(off<0 || off+len>disk.length) break;
                int take=Math.min(len,maxBytes-out.size()); if(take<=0) break;
                out.write(disk,off,take);
                if(out.size()>=maxBytes) break;
                c=nextCluster(c);
            }
            return out.toByteArray();
        }
        void walkFixedRoot() throws Exception {
            int off=volumeStart+(reserved+fatCount*fatSize)*sectorSize;
            int len=rootDirSectors*sectorSize;
            parseDirectory(Arrays.copyOfRange(disk,off,Math.min(disk.length,off+len)),"",0);
        }
        void walkClusterDir(int cluster,String parent,int depth) throws Exception {
            if(depth>8 || cluster<2) return;
            byte[] data=clusterChain(cluster,MAX_VOLUME_BYTES);
            parseDirectory(data,parent,depth);
        }
        void parseDirectory(byte[] bytes,String parent,int depth) throws Exception {
            String longName=null;
            for(int o=0;o+32<=bytes.length;o+=32) {
                int first=bytes[o]&255;
                if(first==0) break;
                if(first==0xe5){longName=null;continue;}
                int attr=bytes[o+11]&255;
                if(attr==0x0f) {
                    String part=lfnPart(bytes,o);
                    if(longName==null) longName=part; else longName=part+longName;
                    continue;
                }
                if((attr&0x08)!=0){longName=null;continue;}
                String shortName=shortName(bytes,o);
                String name=longName==null?shortName:longName;
                longName=null;
                if(name.equals(".")||name.equals("..")) continue;
                int high=u16(bytes,o+20), low=u16(bytes,o+26);
                int cluster=(high<<16)|low;
                long size=u32(bytes,o+28);
                String path=parent.isEmpty()?name:parent+"/"+name;
                if((attr&0x10)!=0) {
                    if(depth<8 && cluster>=2) walkClusterDir(cluster,path,depth+1);
                } else if(size>0 && files.size()<MAX_FILES && size<=MAX_VOLUME_BYTES) {
                    byte[] data;
                    if(fatType==32 || fatType==16 || fatType==12) data=clusterChain(cluster,(int)size);
                    if(cluster<2) data=new byte[0]; else data=clusterChain(cluster,(int)size);
                    if(data.length>=size) files.add(new FileEntry(path,Arrays.copyOf(data,(int)size)));
                }
            }
        }
        static String lfnPart(byte[] b,int o) {
            int[] pos={1,3,5,7,9,14,16,18,20,22,24,28,30};
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            for(int p:pos){int lo=b[o+p]&255,hi=b[o+p+1]&255;if(lo==0&&hi==0)break;if(lo==0xff&&hi==0xff)continue;out.write(lo);out.write(hi);}
            return new String(out.toByteArray(),StandardCharsets.UTF_16LE);
        }
        static String shortName(byte[] b,int o) {
            String base=new String(b,o,8,StandardCharsets.US_ASCII).trim();
            String ext=new String(b,o+8,3,StandardCharsets.US_ASCII).trim();
            return ext.isEmpty()?base:base+"."+ext;
        }
    }
}
