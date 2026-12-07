package app.spicetify.extension.spotify.extensions;
import org.junit.Test;
import static org.junit.Assert.*;
public class NativeOptionDiffTest {
    private NativePlayerSnapshot state(int position,int playing,int shuffle)throws Exception{
        Wire.Writer w=new Wire.Writer(),p=new Wire.Writer(),o=new Wire.Writer();
        p.varint(1,position);w.message(11,p);
        if(playing>=0)w.varint(13,playing);
        if(shuffle>=0){o.varint(1,shuffle);w.message(17,o);}
        return NativePlayerSnapshot.parse(w.toByteArray());
    }
    @Test public void onlyKnownOptionChangesEmit()throws Exception{
        NativePlayerSnapshot a=state(100,1,0),b=state(200,1,0),c=state(200,0,0),d=state(200,1,1),unknown=state(200,-1,-1);
        assertFalse(NativePlayerSnapshot.optionsChanged(a,b));assertTrue(NativePlayerSnapshot.sameOptions(a,b));
        assertTrue(NativePlayerSnapshot.optionsChanged(a,c));assertTrue(NativePlayerSnapshot.optionsChanged(a,d));
        assertFalse(NativePlayerSnapshot.optionsChanged(a,unknown));assertFalse(NativePlayerSnapshot.sameOptions(a,unknown));
        assertFalse(NativePlayerSnapshot.optionsChanged(null,a));assertFalse(NativePlayerSnapshot.sameOptions(null,a));
    }
}
