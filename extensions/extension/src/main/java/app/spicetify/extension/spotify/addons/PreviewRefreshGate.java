package app.spicetify.extension.spotify.addons;

/** Main-thread generation gate. A response started before an edit or pairing change is discarded. */
public final class PreviewRefreshGate {
    private long generation;
    private boolean busy;
    public void invalidate(){generation++;}
    public long begin(){if(busy)return -1;busy=true;return generation;}
    public boolean finish(long ticket){busy=false;return ticket==generation;}
    public boolean busy(){return busy;}
}
