package app.spicetify.extension.spotify.addons;
import org.junit.Test;
import static org.junit.Assert.*;
public class PreviewRefreshGateTest{
    @Test public void noOverlapAndStaleResponsesAreDiscarded(){
        PreviewRefreshGate gate=new PreviewRefreshGate();
        long first=gate.begin();assertTrue(gate.busy());assertEquals(-1,gate.begin());
        gate.invalidate();assertFalse(gate.finish(first));assertFalse(gate.busy());
        long next=gate.begin();assertTrue(gate.finish(next));
        gate.invalidate();long third=gate.begin();gate.invalidate();assertFalse(gate.finish(third));
    }
}
