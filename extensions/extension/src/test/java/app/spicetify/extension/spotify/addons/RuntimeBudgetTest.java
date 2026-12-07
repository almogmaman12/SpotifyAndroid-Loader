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
}
