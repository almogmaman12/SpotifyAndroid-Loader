package app.spicetify.extension.spotify.addons;
import java.util.LinkedHashMap;
import java.util.Map;

/** Process-local counters, never collect track metadata or script output. */
public final class RuntimeMetrics {
    private static final Map<String,Stats> STATS=new LinkedHashMap<>();
    private static long dropped,budgetSkipped,rateSkipped;
    private static final class Stats {long runs,failures,totalMs,maxMs,skipped,cpuSamples,totalHostCpuMs,maxHostCpuMs;}
    private RuntimeMetrics(){}
    static synchronized void dropped(){if(dropped<Long.MAX_VALUE)dropped++;}
    private static Stats stats(String id){
        Stats s=STATS.get(id);
        if(s==null){
            if(STATS.size()>=32)STATS.remove(STATS.keySet().iterator().next());
            s=new Stats();STATS.put(id,s);
        }
        return s;
    }
    static synchronized void skipped(String id,boolean budget){
        Stats s=stats(id);if(s.skipped<Long.MAX_VALUE)s.skipped++;
        if(budget){if(budgetSkipped<Long.MAX_VALUE)budgetSkipped++;}else if(rateSkipped<Long.MAX_VALUE)rateSkipped++;
    }
    public static synchronized String skippedSummary(){return budgetSkipped+" batch-budget skips · "+rateSkipped+" per-add-on quota skips";}
    static synchronized void sample(String id,long ms,boolean success){sample(id,ms,-1,success);}
    static synchronized void sample(String id,long ms,long hostCpuMs,boolean success){
        Stats s=stats(id);
        ms=Math.max(0,Math.min(ms,60000));
        if(s.runs>=1000000){s.runs=0;s.failures=0;s.totalMs=0;s.maxMs=0;s.cpuSamples=0;s.totalHostCpuMs=0;s.maxHostCpuMs=0;}
        s.runs++;if(!success)s.failures++;s.totalMs+=ms;s.maxMs=Math.max(s.maxMs,ms);
        if(hostCpuMs>=0){long cpu=Math.min(60000,hostCpuMs);s.cpuSamples++;s.totalHostCpuMs+=cpu;s.maxHostCpuMs=Math.max(s.maxHostCpuMs,cpu);}
    }
    public static synchronized String summary(String id){
        Stats s=STATS.get(id);if(s==null)return "No samples in this process";
        if(s.runs==0)return "No attempts · "+s.skipped+" quota/budget skips";
        return s.runs+" attempts · "+s.failures+" failures · "+s.totalMs/s.runs+" ms mean · "+s.maxMs+" ms max"+(s.skipped==0?"":" · "+s.skipped+" quota/budget skips")+(s.cpuSamples==0?"":" · "+s.totalHostCpuMs/s.cpuSamples+" ms host CPU mean");
    }
    /** Aggregate only: never include add-on IDs, source URLs, settings, logs or track data. */
    public static synchronized String redactedReport(){
        long runs=0,failures=0,total=0,max=0,cpuSamples=0,cpuTotal=0,cpuMax=0;
        for(Stats s:STATS.values()){
            runs+=s.runs;failures+=s.failures;total+=s.totalMs;max=Math.max(max,s.maxMs);
            cpuSamples+=s.cpuSamples;cpuTotal+=s.totalHostCpuMs;cpuMax=Math.max(cpuMax,s.maxHostCpuMs);
        }
        return "Runtime diagnostics (process-local aggregate)\n"
            +"Retained package counters: "+STATS.size()+"\nAttempts: "+runs+"\nFailures: "+failures
            +"\nElapsed mean/max ms: "+(runs==0?"Unavailable":(total/runs)+" / "+max)
            +"\nHost worker CPU mean/max ms: "+(cpuSamples==0?"Unavailable":(cpuTotal/cpuSamples)+" / "+cpuMax)
            +"\nBusy dispatch drops: "+dropped+"\nBatch budget skips: "+budgetSkipped+"\nQuota skips: "+rateSkipped
            +"\nHost CPU excludes the separate WebView JavaScript process; no per-add-on memory attribution. Counters are bounded and reset on process restart.";
    }
    public static synchronized long droppedEvents(){return dropped;}
    public static synchronized void reset(){STATS.clear();dropped=0;budgetSkipped=0;rateSkipped=0;}
}
