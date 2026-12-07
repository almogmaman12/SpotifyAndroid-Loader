package app.spicetify.extension.spotify.addons;
import org.junit.Test;
import static org.junit.Assert.*;
public class RuntimeMetricsTest{
    @Test public void aggregateAndReset(){
        RuntimeMetrics.reset();RuntimeMetrics.sample("test",10,true);RuntimeMetrics.sample("test",30,false);RuntimeMetrics.dropped();
        assertEquals("2 attempts · 1 failures · 20 ms mean · 30 ms max",RuntimeMetrics.summary("test"));
        assertEquals(1,RuntimeMetrics.droppedEvents());RuntimeMetrics.reset();assertEquals(0,RuntimeMetrics.droppedEvents());
    }
    @Test public void redactedAggregateDoesNotExposePackageIdentifiers(){
        RuntimeMetrics.reset();
        RuntimeMetrics.sample("private-addon-unique-id",10,2,true);
        RuntimeMetrics.sample("private-addon-unique-id",30,6,false);
        RuntimeMetrics.sample("other-private-id",20,-1,true);
        RuntimeMetrics.skipped("other-private-id",true);
        RuntimeMetrics.skipped("other-private-id",false);
        RuntimeMetrics.dropped();
        String report=RuntimeMetrics.redactedReport();
        assertFalse(report.contains("private-addon-unique-id"));
        assertFalse(report.contains("other-private-id"));
        assertTrue(report.contains("Attempts: 3"));
        assertTrue(report.contains("Failures: 1"));
        assertTrue(report.contains("Elapsed mean/max ms: 20 / 30"));
        assertTrue(report.contains("Host worker CPU mean/max ms: 4 / 6"));
        assertTrue(report.contains("Busy dispatch drops: 1"));
        assertTrue(report.contains("Batch budget skips: 1"));
        assertTrue(report.contains("Quota skips: 1"));
        RuntimeMetrics.reset();
        assertTrue(RuntimeMetrics.redactedReport().contains("Attempts: 0"));
        assertTrue(RuntimeMetrics.redactedReport().contains("Host worker CPU mean/max ms: Unavailable"));
    }
}
