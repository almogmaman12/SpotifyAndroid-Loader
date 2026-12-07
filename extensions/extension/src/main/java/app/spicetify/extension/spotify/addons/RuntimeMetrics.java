package app.spicetify.extension.spotify.addons;
import java.util.LinkedHashMap;
import java.util.Map;

/** Process-local counters, never collect track metadata or script output. */
public final class RuntimeMetrics {
    private static final Map<String,Stats> STATS=new LinkedHashMap<>();
    private static long dropped;
    private static final class Stats {long runs,failures,totalMs,maxMs;}
    private RuntimeMetrics(){}
    static synchronized void dropped(){if(dropped<Long.MAX_VALUE)dropped++;}
    static synchronized void sample(String id,long ms,boolean success){
        Stats s=STATS.get(id);
        if(s==null){
            if(STATS.size()>=32)STATS.remove(STATS.keySet().iterator().next());
            s=new Stats();STATS.put(id,s);
        }
        ms=Math.max(0,Math.min(ms,60000));
        if(s.runs>=1000000){s.runs=0;s.failures=0;s.totalMs=0;s.maxMs=0;}
        s.runs++;if(!success)s.failures++;s.totalMs+=ms;s.maxMs=Math.max(s.maxMs,ms);
    }
    public static synchronized String summary(String id){
        Stats s=STATS.get(id);if(s==null)return "No samples in this process";
        return s.runs+" attempts · "+s.failures+" failures · "+s.totalMs/s.runs+" ms mean · "+s.maxMs+" ms max";
    }
    public static synchronized long droppedEvents(){return dropped;}
    public static synchronized void reset(){STATS.clear();dropped=0;}
}
