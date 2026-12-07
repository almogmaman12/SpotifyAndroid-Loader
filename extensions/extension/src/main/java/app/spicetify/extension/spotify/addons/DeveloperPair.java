package app.spicetify.extension.spotify.addons;

import android.os.SystemClock;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.Proxy;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.X509TrustManager;
import org.json.JSONException;
import org.json.JSONObject;

/** Explicit preview-only local TLS pairing; no persistent credentials or global TLS changes. */
public final class DeveloperPair {
    public final String host,fingerprint;
    public final int port;
    private final String token;
    private final long pairedAt=SystemClock.elapsedRealtime();
    public boolean expired(){return SystemClock.elapsedRealtime()-pairedAt>=900000L;}
    private DeveloperPair(String host,int port,String fingerprint,String token){this.host=host;this.port=port;this.fingerprint=fingerprint;this.token=token;}
    static boolean privateHost(String host){
        if(host==null||!host.matches("(?:0|[1-9][0-9]{0,2})(?:\\.(?:0|[1-9][0-9]{0,2})){3}"))return false;
        String[] parts=host.split("\\.");int[] a=new int[4];
        for(int i=0;i<4;i++){a[i]=Integer.parseInt(parts[i]);if(a[i]>255)return false;}
        return "127.0.0.1".equals(host)||a[0]==10||a[0]==172&&a[1]>=16&&a[1]<=31||a[0]==192&&a[1]==168;
    }
    public static DeveloperPair parse(String raw)throws JSONException{
        if(raw==null||raw.length()>1024)throw new JSONException("Invalid pairing code");
        JSONObject obj=StrictJson.object(raw,1024);
        if(obj.length()!=5||!Integer.valueOf(1).equals(obj.get("schema"))||!(obj.get("port") instanceof Integer)||
            !(obj.get("host") instanceof String)||!(obj.get("fingerprint") instanceof String)||!(obj.get("token") instanceof String))throw new JSONException("Invalid pairing fields");
        String host=obj.getString("host"),pin=obj.getString("fingerprint"),token=obj.getString("token");int port=obj.getInt("port");
        if(!privateHost(host)||port<1024||port>65535||!pin.matches("[a-f0-9]{64}")||!token.matches("[a-f0-9]{64}"))throw new JSONException("Invalid pairing address or credentials");
        return new DeveloperPair(host,port,pin,token);
    }
    public String fetch()throws Exception{
        if(expired())throw new java.io.IOException("Pairing expired");
        SSLContext tls=SSLContext.getInstance("TLS");
        tls.init(null,new javax.net.ssl.TrustManager[]{new X509TrustManager(){
            @Override public void checkClientTrusted(X509Certificate[] chain,String auth)throws CertificateException{throw new CertificateException("Client certificates not supported");}
            @Override public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
            @Override public void checkServerTrusted(X509Certificate[] chain,String auth)throws CertificateException{
                if(chain==null||chain.length!=1)throw new CertificateException("Unexpected pairing certificate chain");
                chain[0].checkValidity();
                String pin=AddonSource.fingerprint(chain[0].getEncoded());
                if(!MessageDigest.isEqual(pin.getBytes(StandardCharsets.US_ASCII),fingerprint.getBytes(StandardCharsets.US_ASCII)))
                    throw new CertificateException("Pairing certificate mismatch");
            }
        }},null);
        HttpsURLConnection connection=(HttpsURLConnection)new URL("https://"+host+":"+port+"/addon.json").openConnection(Proxy.NO_PROXY);
        connection.setSSLSocketFactory(tls.getSocketFactory());
        // Keep the platform hostname verifier: the paired certificate includes the exact IP SAN.
        connection.setInstanceFollowRedirects(false);connection.setUseCaches(false);
        connection.setConnectTimeout(5000);connection.setReadTimeout(5000);
        connection.setRequestProperty("Authorization","Bearer "+token);
        connection.setRequestProperty("Connection","close");
        connection.setRequestProperty("Accept","application/json");
        long deadline=SystemClock.elapsedRealtime()+12000;
        try{
            if(connection.getResponseCode()!=200)throw new java.io.IOException("Local preview request refused");
            String type=connection.getContentType();
            if(type==null||!type.toLowerCase(java.util.Locale.ROOT).startsWith("application/json")||connection.getContentLength()>AddonPackage.MAX_BYTES)
                throw new java.io.IOException("Invalid preview response");
            try(InputStream in=connection.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[4096];int n;
                while((n=in.read(buf))!=-1){
                    if(SystemClock.elapsedRealtime()>deadline||out.size()+n>AddonPackage.MAX_BYTES)throw new java.io.IOException("Preview limit exceeded");
                    out.write(buf,0,n);
                }
                String raw=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(out.toByteArray())).toString();
                if(AddonPackage.parse(raw).script==null)throw new JSONException("JavaScript preview required");
                return raw;
            }
        }finally{connection.disconnect();}
    }
}
