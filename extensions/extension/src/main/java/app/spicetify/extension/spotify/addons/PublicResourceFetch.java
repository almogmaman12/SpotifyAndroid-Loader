package app.spicetify.extension.spotify.addons;

import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.Locale;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import javax.net.ssl.*;

/** Isolated public IPv4 HTTPS GET. No HTTP client globals, redirects, cookies, proxy or tokens. */
final class PublicResourceFetch {
    private static final int MAX_BODY=8192,MAX_HEADERS=8192;
    private static final ScheduledExecutorService WATCH=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"Addon HTTPS timeout");t.setDaemon(true);return t;});
    private static final java.util.concurrent.atomic.AtomicBoolean BUSY=new java.util.concurrent.atomic.AtomicBoolean();
    private static final ExecutorService IO=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"Addon HTTPS");t.setDaemon(true);return t;});
    private static long last=-10000;
    private PublicResourceFetch(){}
    static boolean publicAddress(InetAddress a){
        byte[] b=a.getAddress();if(b.length!=4)return false;
        int x=b[0]&255,y=b[1]&255,z=b[2]&255;
        return x>0&&x<224&&x!=10&&x!=127&&!(x==100&&y>=64&&y<=127)&&!(x==169&&y==254)&&
            !(x==172&&y>=16&&y<=31)&&!(x==192&&(y==168||y==0||y==88&&z==99))&&
            !(x==198&&(y==18||y==19||y==51&&z==100))&&!(x==203&&y==0&&z==113);
    }
    static String get(NetworkResource resource,BooleanSupplier current){
        if(!current.getAsBoolean()||!BUSY.compareAndSet(false,true))return null;
        long now=android.os.SystemClock.elapsedRealtime();
        if(now-last<10000){BUSY.set(false);return null;}last=now;
        AtomicReference<Socket> socket=new AtomicReference<>();
        java.util.concurrent.atomic.AtomicBoolean cancelled=new java.util.concurrent.atomic.AtomicBoolean();
        Runnable cancel=()->{cancelled.set(true);close(socket.get());};
        Future<String> work=IO.submit(()->{
            try{return fetch(resource,()->!cancelled.get()&&current.getAsBoolean(),socket);}
            finally{close(socket.get());BUSY.set(false);}
        });
        ScheduledFuture<?> timeout=WATCH.schedule(cancel,8,TimeUnit.SECONDS);
        try{return work.get(8,TimeUnit.SECONDS);}
        catch(Exception error){cancel.run();if(error instanceof InterruptedException)Thread.currentThread().interrupt();return null;}
        finally{timeout.cancel(false);}
    }
    private static void close(Socket socket){if(socket!=null)try{socket.close();}catch(IOException ignored){}}
    private static String fetch(NetworkResource r,BooleanSupplier current,AtomicReference<Socket> ref)throws Exception{
        if(!current.getAsBoolean())return null;
        InetAddress selected=null;
        for(InetAddress a:InetAddress.getAllByName(r.host)){
            if(a.getAddress().length==4){if(!publicAddress(a))return null;if(selected==null)selected=a;}
            // Never connect using IPv6; reject local IPv6 answers as well.
            else if(a.isAnyLocalAddress()||a.isLoopbackAddress()||a.isLinkLocalAddress()||a.isSiteLocalAddress()||a.isMulticastAddress()||((a.getAddress()[0]&0xfe)==0xfc))return null;
        }
        if(selected==null||!current.getAsBoolean())return null;
        Socket raw=new Socket(Proxy.NO_PROXY);ref.set(raw);
        if(!current.getAsBoolean())return null;
        raw.connect(new InetSocketAddress(selected,443),3000);raw.setSoTimeout(3000);
        SSLContext tls=SSLContext.getInstance("TLS");tls.init(null,null,null);
        try(SSLSocket secure=(SSLSocket)tls.getSocketFactory().createSocket(raw,r.host,443,true)){
            ref.set(secure);secure.setSoTimeout(3000);
            SSLParameters params=secure.getSSLParameters();params.setEndpointIdentificationAlgorithm("HTTPS");secure.setSSLParameters(params);
            if(!current.getAsBoolean())return null;
            secure.startHandshake();
            if(!current.getAsBoolean())return null;
            OutputStream out=secure.getOutputStream();
            out.write(("GET "+r.path+" HTTP/1.0\r\nHost: "+r.host+"\r\nUser-Agent: SpotifyAndroid-Loader/1\r\nAccept: application/json\r\nAccept-Encoding: identity\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));out.flush();
            String response=parse(secure.getInputStream());
            return current.getAsBoolean()?response:null;
        }
    }
    private static String line(InputStream in,int[] count)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        while(true){
            int c=in.read();if(c<0||++count[0]>MAX_HEADERS)throw new IOException("HTTPS header limit");
            if(c=='\r'){if(in.read()!='\n'||++count[0]>MAX_HEADERS)throw new IOException("Invalid line");return b.toString("US-ASCII");}
            if(c<32||c>126)throw new IOException("Invalid header");b.write(c);
        }
    }
    static String parse(InputStream source)throws IOException{
        InputStream in=new BufferedInputStream(source);int[] count={0};
        if(!line(in,count).matches("HTTP/1\\.[01] 200(?: [ -~]*)?"))throw new IOException("Only HTTP 200 accepted");
        int length=-1;boolean json=false;
        for(String l;!(l=line(in,count)).isEmpty();){
            int colon=l.indexOf(':');if(colon<1)throw new IOException("Invalid header");
            String key=l.substring(0,colon).toLowerCase(Locale.ROOT),value=l.substring(colon+1).trim();
            if("transfer-encoding".equals(key)||"content-encoding".equals(key)&&!"identity".equalsIgnoreCase(value))throw new IOException("Unsupported encoding");
            if("content-length".equals(key)){
                if(length!=-1||!value.matches("[0-9]{1,5}"))throw new IOException("Invalid length");
                length=Integer.parseInt(value);if(length>MAX_BODY)throw new IOException("Body too large");
            }
            if("content-type".equals(key)){
                if(json||!value.toLowerCase(Locale.ROOT).matches("application/json(?:; *charset=utf-8)?"))throw new IOException("JSON required");json=true;
            }
        }
        if(!json)throw new IOException("JSON required");
        ByteArrayOutputStream body=new ByteArrayOutputStream();byte[] b=new byte[1024];
        while(length<0||body.size()<length){
            int n=in.read(b,0,length<0?b.length:Math.min(b.length,length-body.size()));
            if(n<0)break;if(body.size()+n>MAX_BODY)throw new IOException("Body too large");body.write(b,0,n);
        }
        if(length>=0&&body.size()!=length)throw new IOException("Incomplete body");
        return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(body.toByteArray())).toString();
    }
}
