package app.spicetify.extension.spotify.addons;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.net.ssl.HttpsURLConnection;

/** No mutable branch URLs, redirects, credentials, or arbitrary network destinations. */
public final class AddonSource {
    private static final Pattern SOURCE = Pattern.compile(
            "https://raw\\.githubusercontent\\.com/([A-Za-z0-9-]+)/([A-Za-z0-9_.-]+)/([a-fA-F0-9]{40})/((?:[A-Za-z0-9_-][A-Za-z0-9_.-]*/)*[A-Za-z0-9_-][A-Za-z0-9_.-]*\\.json)");
    private AddonSource() {}

    public static String publisher(String source) {
        Matcher match = SOURCE.matcher(source);
        if (source.length() > 512 || !match.matches()) throw new IllegalArgumentException(
                "Use a raw.githubusercontent.com URL pinned to a full commit SHA and a JSON file");
        return (match.group(1) + "/" + match.group(2)).toLowerCase(Locale.ROOT);
    }

    public static String path(String source) {
        publisher(source);
        Matcher match=SOURCE.matcher(source);
        if(!match.matches()) throw new IllegalArgumentException("Invalid source");
        return match.group(4);
    }

    /** A repository-root-relative path, anchored to the exact catalog commit. */
    public static String atSameCommit(String source, String path) {
        publisher(source);
        Matcher match = SOURCE.matcher(source);
        if (!match.matches()) throw new IllegalArgumentException("Invalid source");
        String result = "https://raw.githubusercontent.com/" + match.group(1) + "/" + match.group(2) + "/" + match.group(3) + "/" + path;
        publisher(result);
        return result;
    }

    static String assetAtSameCommit(String source,String path){
        publisher(source);
        if(path.length()>256||!path.matches("(?:[A-Za-z0-9_-][A-Za-z0-9_.-]*/)*[A-Za-z0-9_-][A-Za-z0-9_.-]*\\.(?:png|jpg|jpeg)"))
            throw new IllegalArgumentException("Invalid image path");
        Matcher match=SOURCE.matcher(source);if(!match.matches())throw new IllegalArgumentException("Invalid source");
        return "https://raw.githubusercontent.com/"+match.group(1)+"/"+match.group(2)+"/"+match.group(3)+"/"+path;
    }
    static String atCommit(String source,String sha){
        publisher(source);
        if(!sha.matches("[a-f0-9]{40}"))throw new IllegalArgumentException("Invalid historical commit");
        Matcher match=SOURCE.matcher(source);if(!match.matches())throw new IllegalArgumentException("Invalid source");
        return "https://raw.githubusercontent.com/"+match.group(1)+"/"+match.group(2)+"/"+sha+"/"+match.group(4);
    }
    public static String download(String source) throws IOException {
        publisher(source);
        return fetch(source, null);
    }

    /** Resolve the public repository's default branch HEAD, then download by immutable commit. */
    public static String latest(String source) throws IOException {
        publisher(source);
        Matcher match = SOURCE.matcher(source);
        if (!match.matches()) throw new IllegalArgumentException("Invalid source");
        String repo = match.group(1) + "/" + match.group(2);
        String sha = fetch("https://api.github.com/repos/" + repo + "/commits/HEAD", "application/vnd.github.sha").trim();
        if (!sha.matches("[a-fA-F0-9]{40}")) throw new IOException("GitHub did not return a commit SHA");
        String pinned = "https://raw.githubusercontent.com/" + repo + "/" + sha + "/" + match.group(4);
        publisher(pinned);
        return pinned;
    }

    private static String fetch(String source, String accept) throws IOException {
        byte[] raw=fetchBytes(source,accept,AddonPackage.MAX_BYTES);
        return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(raw)).toString();
    }

    static byte[] fetchBytes(String source,String accept,int maximum)throws IOException{
        HttpsURLConnection connection = (HttpsURLConnection) new URL(source).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("User-Agent", "SpotifyAndroid-Loader");
        if (accept != null) connection.setRequestProperty("Accept", accept);
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(10000);
        try {
            if (connection.getResponseCode() != 200) throw new IOException("GitHub returned " + connection.getResponseCode());
            if (connection.getContentLength() > maximum) throw new IOException("Package too large");
            try (InputStream input = connection.getInputStream(); ByteArrayOutputStream result = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int read;
                long deadline = android.os.SystemClock.elapsedRealtime() + 15000;
                while ((read = input.read(buffer)) != -1) {
                    if (android.os.SystemClock.elapsedRealtime() > deadline) throw new IOException("Download timed out");
                    if (result.size() + read > maximum) throw new IOException("Package too large");
                    result.write(buffer, 0, read);
                }
                return result.toByteArray();
            }
        } finally {
            connection.disconnect();
        }
    }

    public static String fingerprint(String text) {return fingerprint(text.getBytes(StandardCharsets.UTF_8));}
    static String fingerprint(byte[] bytes) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder hex = new StringBuilder();
            for (byte value : hash) hex.append(String.format(Locale.ROOT, "%02x", value & 255));
            return hex.toString();
        } catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
}
