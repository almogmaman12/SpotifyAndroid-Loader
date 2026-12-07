package app.spicetify.extension.spotify.addons;
import org.junit.Test;
import static org.junit.Assert.*;
public class RuntimeMetricsTest{
    @Test public void aggregateAndReset(){
        RuntimeMetrics.reset();RuntimeMetrics.sample("test",10,true);RuntimeMetrics.sample("test",30,false);RuntimeMetrics.dropped();
        assertEquals("2 attempts · 1 failures · 20 ms mean · 30 ms max",RuntimeMetrics.summary("test"));
        assertEquals(1,RuntimeMetrics.droppedEvents());RuntimeMetrics.reset();assertEquals(0,RuntimeMetrics.droppedEvents());
    }
}
