package app.spicetify.extension.spotify.extensions;
import org.junit.Test;
import static org.junit.Assert.*;
public class NativeQueueEditTest {
    private static final String A="spotify:track:"+"a".repeat(22),B="spotify:track:"+"b".repeat(22),C="spotify:track:"+"c".repeat(22);
    private static final long REV=9007199254740993L;
    private byte[] provided(String uri,String uid,boolean restricted){
        Wire.Writer track=new Wire.Writer(),p=new Wire.Writer(),meta=new Wire.Writer();
        track.string(1,uri);track.string(2,uid);meta.string(1,"title");meta.string(2,"synthetic");
        track.message(3,meta);p.message(1,track);p.string(4,"fixture-provider");
        if(restricted)p.string(3,"restricted");return p.toByteArray();
    }
    private byte[] queue(byte[]... tracks){return queueWithRevision(REV,tracks);}
    private byte[] queueWithRevision(long revision,byte[]... tracks){
        Wire.Writer q=new Wire.Writer();q.varint(1,revision);q.bytes(2,provided(A,"current",false));
        for(byte[] t:tracks)q.bytes(3,t);
        q.bytes(4,provided(C,"previous",false));return q.toByteArray();
    }
    @Test public void moveAndRemovePreserveRawEntriesAndRevision()throws Exception{
        byte[] b=provided(B,"b",false),c=provided(C,"c",false),raw=queue(b,c);
        NativeWriteRequest move=NativeQueueEdit.build(raw,A,"current","queueMove:"+REV+":0:1:"+B);
        assertNotNull(move);assertEquals("SetQueue",move.method);
        Wire.Reader r=new Wire.Reader(move.body);
        assertTrue(r.next());assertEquals(1,r.field());assertArrayEquals(c,r.bytes());
        assertTrue(r.next());assertEquals(1,r.field());assertArrayEquals(b,r.bytes());
        assertTrue(r.next());assertEquals(2,r.field());assertArrayEquals(provided(C,"previous",false),r.bytes());
        assertTrue(r.next());assertEquals(3,r.field());assertEquals(REV,r.varint());
        assertTrue(r.next());assertEquals(4,r.field());Wire.Reader opts=r.message();
        assertTrue(opts.next());assertEquals(2,opts.field());assertEquals(1,opts.varint());assertFalse(opts.next());assertFalse(r.next());
        NativeWriteRequest remove=NativeQueueEdit.build(raw,A,"current","queueRemove:"+REV+":0:"+B);
        assertNotNull(remove);r=new Wire.Reader(remove.body);
        assertTrue(r.next());assertEquals(1,r.field());assertArrayEquals(c,r.bytes());
        assertTrue(r.next());assertEquals(2,r.field());
    }
    @Test public void staleAmbiguousRestrictedOrIncompleteDataCannotMutate()throws Exception{
        byte[] b=provided(B,"b",false),c=provided(C,"c",false),raw=queue(b,c);
        assertNull(NativeQueueEdit.build(raw,A,"current","queueRemove:1:0:"+B));
        assertNull(NativeQueueEdit.build(raw,A,"wrong","queueRemove:"+REV+":0:"+B));
        assertNull(NativeQueueEdit.build(raw,A,"current","queueRemove:"+REV+":0:"+C));
        assertNull(NativeQueueEdit.build(raw,A,"current","queueMove:"+REV+":0:0:"+B));
        assertNull(NativeQueueEdit.build(queue(b,provided(C,"b",false)),A,"current","queueRemove:"+REV+":0:"+B));
        assertNull(NativeQueueEdit.build(queue(provided(B,"b",true),c),A,"current","queueRemove:"+REV+":0:"+B));
        assertNull(NativeQueueEdit.build(queue(b,provided(C,"c",true)),A,"current","queueMove:"+REV+":0:1:"+B));
        byte[][] many=new byte[65][];java.util.Arrays.fill(many,b);
        assertNull(NativeQueueEdit.build(queue(many),A,"current","queueRemove:"+REV+":0:"+B));
        assertNull(NativeQueueEdit.build(raw,A,"current","queueRemove:9999999999999999999:0:"+B));
    }
    @Test public void signedRevisionMatchesExactWireBits()throws Exception{
        byte[] raw=queueWithRevision(Long.MIN_VALUE,provided(B,"b",false),provided(C,"c",false));
        NativeWriteRequest edit=NativeQueueEdit.build(raw,A,"current","queueRemove:-9223372036854775808:0:"+B);
        assertNotNull(edit);
        Wire.Reader r=new Wire.Reader(edit.body);
        while(r.next()){
            if(r.field()==3){assertEquals(Long.MIN_VALUE,r.varint());break;}
            r.skip();
        }
        assertEquals(3,r.field());
        assertNull(NativeQueueEdit.build(raw,A,"current","queueRemove:-9223372036854775807:0:"+B));
        assertNull(NativeQueueEdit.build(raw,A,"current","queueRemove:-9223372036854775809:0:"+B));
        assertNull(NativeQueueEdit.build(raw,A,"current","queueRemove:-0:0:"+B));
        assertNull(NativeQueueEdit.build(raw,A,"other","queueRemove:-9223372036854775808:0:"+B));
    }
    @Test public void malformedWireLengthsAndTagsAreRefused()throws Exception{
        assertThrows(java.io.IOException.class,()->new Wire.Reader(new byte[]{0}).next());
        Wire.Reader r=new Wire.Reader(new byte[]{10,(byte)128,(byte)128,(byte)128,(byte)128,16});
        assertTrue(r.next());assertThrows(java.io.IOException.class,r::bytes);
        Wire.Reader bad=new Wire.Reader(new byte[]{8,(byte)128,(byte)128,(byte)128,(byte)128,(byte)128,(byte)128,(byte)128,(byte)128,(byte)128,2});
        assertTrue(bad.next());assertThrows(java.io.IOException.class,bad::varint);
    }
}
