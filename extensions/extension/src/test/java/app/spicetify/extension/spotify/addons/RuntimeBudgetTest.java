package app.spicetify.extension.spotify.addons;
import org.junit.Test;
import static org.junit.Assert.*;
public class RuntimeBudgetTest{
    @Test public void boundedAutomaticQuotaAndExplicitActions(){
        RuntimeBudget budget=new RuntimeBudget();
        for(int i=0;i<30;i++)assertTrue(budget.allow("a",1000,false));
        assertFalse(budget.allow("a",60999,false));assertTrue(budget.allow("a",60999,true));
        assertTrue(budget.allow("b",60999,false));assertTrue(budget.allow("a",61000,false));
        assertFalse(RuntimeBudget.exhausted(10,8009));assertTrue(RuntimeBudget.exhausted(10,8010));
    }
    @Test public void skippedMetricsDoNotDivideByZero(){
        RuntimeMetrics.reset();RuntimeMetrics.skipped("a",true);RuntimeMetrics.skipped("a",false);
        assertEquals("No attempts · 2 quota/budget skips",RuntimeMetrics.summary("a"));
        assertEquals("1 batch-budget skips · 1 per-add-on quota skips",RuntimeMetrics.skippedSummary());
        RuntimeMetrics.sample("a",20,true);assertTrue(RuntimeMetrics.summary("a").contains("2 quota/budget skips"));
        RuntimeMetrics.reset();
    }

    @org.junit.Test public void fullRegistryDoesNotResetAnActiveAutomaticQuota() {
        RuntimeBudget budget = new RuntimeBudget();
        for (int i = 0; i < RuntimeBudget.MAX_AUTO; i++) {
            org.junit.Assert.assertTrue(budget.allow("active", 0, false));
        }
        for (int i = 1; i < RuntimeBudget.MAX_TRACKED_AUTO; i++) {
            org.junit.Assert.assertTrue(budget.allow("other-" + i, 1, false));
        }
        org.junit.Assert.assertFalse(budget.allow("new", 2, false));
        org.junit.Assert.assertTrue(budget.allow("new", 2, true));
        org.junit.Assert.assertFalse(budget.allow("active", 2, false));
        org.junit.Assert.assertTrue(budget.allow("new", RuntimeBudget.WINDOW_MS, false));
    }
}
