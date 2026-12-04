package mas;

import arc.Core;
import arc.files.Fi;
import arc.struct.Seq;
import arc.util.serialization.Json;
import arc.util.serialization.JsonReader;
import arc.util.serialization.JsonValue;
import mindustry.Vars;

import java.io.ByteArrayOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

/** The key and the choice of receiver belong to this installation. */
final class DeliveryConnection {
    String endpoint = (Vars.android ? "https" : "http") + "://127.0.0.1:8384";
    String key = "";
    String certificate = "";
    String folder = "", folderLabel = "", receiver = "", receiverLabel = "";

    private static Fi profile() {
        Fi base = Vars.android ? new Fi(AndroidTreeSyncStore.noBackupDirectory()) : Core.settings.getDataDirectory();
        return base.child("mas-private").child("delivery.json");
    }

    static DeliveryConnection load() {
        Fi file = profile();
        if (!file.exists()) return new DeliveryConnection();
        return new Json().fromJson(DeliveryConnection.class, file);
    }

    void save() throws IOException {
        Fi target = profile(), temporary = target.sibling("delivery.tmp");
        target.parent().mkdirs();
        try {
            try (FileOutputStream out = new FileOutputStream(temporary.file())) {
                out.write(new Json().toJson(this).getBytes(StandardCharsets.UTF_8));
                out.getFD().sync();
            }
            if (Vars.android) {
                if (!temporary.file().renameTo(target.file())) throw new IOException("Cannot save authorization.");
            } else DesktopSyncStore.replacePrivateFile(temporary, target);
        } finally {
            temporary.delete();
        }
    }

    static void disconnect() throws IOException {
        Fi target = profile();
        for (Fi file : new Fi[]{target.sibling("delivery.tmp"), target}) {
            if (file.exists() && !file.delete()) throw new IOException("Cannot remove authorization.");
        }
    }

    static final class Choice {
        final String folder, folderLabel, device, name;

        Choice(String folder, String folderLabel, String device, String name) {
            this.folder = folder;
            this.folderLabel = folderLabel;
            this.device = device;
            this.name = name;
        }
    }

    Seq<Choice> choices() throws IOException {
        String self = get("system/status").getString("myID");
        Map<String, String> names = new HashMap<>();
        for (JsonValue device : get("config/devices")) {
            String id = device.getString("deviceID");
            if (!id.equals(self)) names.put(id, device.getString("name", ""));
        }
        Seq<Choice> choices = new Seq<>();
        for (JsonValue item : get("config/folders")) {
            String id = item.getString("id"), label = item.getString("label", "");
            for (JsonValue member : item.get("devices")) {
                String device = member.getString("deviceID");
                if (names.containsKey(device)) choices.add(new Choice(id, label, device, names.get(device)));
            }
        }
        return choices;
    }

    String selectedLocalDevice() throws IOException {
        for (JsonValue item : get("config/folders")) {
            if (!folder.equals(item.getString("id"))) continue;
            for (JsonValue member : item.get("devices")) {
                if (receiver.equals(member.getString("deviceID"))) {
                    String self = get("system/status").getString("myID");
                    if (!self.isEmpty() && !self.equals(receiver)) return self;
                }
            }
        }
        throw new IOException("receiver");
    }

    boolean sameSelection(DeliveryConnection other) {
        return folder.equals(other.folder) && receiver.equals(other.receiver) && endpoint.equals(other.endpoint)
                && key.equals(other.key) && certificate.equals(other.certificate);
    }

    URI guiAddress() throws IOException {
        URI uri;
        try { uri = URI.create(endpoint.trim()); }
        catch (IllegalArgumentException invalid) { throw new IOException("endpoint"); }
        String host = uri.getHost();
        if (!("127.0.0.1".equals(host) || "localhost".equalsIgnoreCase(host) || "[::1]".equals(host))
                || !("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) || uri.getUserInfo() != null
                || uri.getQuery() != null || uri.getFragment() != null || uri.getPort() > 65535
                || !("".equals(uri.getPath()) || "/".equals(uri.getPath()))) throw new IOException("endpoint");
        return uri;
    }

    JsonValue get(String path) throws IOException {
        URI uri = guiAddress();
        String host = uri.getHost();
        if (key.trim().isEmpty() || key.indexOf('\r') >= 0 || key.indexOf('\n') >= 0) throw new IOException("key");
        // Use a literal loopback address even when the player entered localhost.
        URL url = new URL(uri.getScheme(), "[::1]".equals(host) ? host : "127.0.0.1", uri.getPort(), "/rest/" + path);
        HttpURLConnection http = (HttpURLConnection)url.openConnection(Proxy.NO_PROXY);
        try {
            if (!certificate.isEmpty()) {
                if (!(http instanceof HttpsURLConnection)) throw new IOException("certificate");
                pin((HttpsURLConnection)http);
            }
            http.setConnectTimeout(3000);
            http.setReadTimeout(5000);
            http.setInstanceFollowRedirects(false);
            http.setUseCaches(false);
            http.setRequestProperty("X-API-Key", key.trim());
            int code = http.getResponseCode();
            if (code == 401 || code == 403) throw new IOException("key");
            if (code != 200) throw new IOException("unavailable");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (InputStream in = http.getInputStream()) {
                Hashing.copy(in, bytes, 4L * 1024 * 1024);
            }
            return new JsonReader().parse(bytes.toString("UTF-8"));
        } finally {
            http.disconnect();
        }
    }

    private void pin(HttpsURLConnection connection) throws IOException {
        String hex = certificate.replace(":", "").replace(" ", "");
        if (!hex.matches("[0-9a-fA-F]{64}")) throw new IOException("certificate");
        byte[] expected = new byte[32];
        for (int i = 0; i < expected.length; i++) expected[i] = (byte)Integer.parseInt(hex.substring(2*i, 2*i+2), 16);
        X509TrustManager verifier = new X509TrustManager() {
            public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
            public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                throw new CertificateException("Server certificate required.");
            }
            public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                if (chain == null || chain.length == 0) throw new CertificateException("Missing server certificate.");
                try {
                    chain[0].checkValidity();
                    if (!MessageDigest.isEqual(expected, MessageDigest.getInstance("SHA-256").digest(chain[0].getEncoded())))
                        throw new CertificateException("Certificate mismatch.");
                } catch (java.security.NoSuchAlgorithmException error) { throw new CertificateException(error); }
            }
        };
        try {
            SSLContext tls = SSLContext.getInstance("TLS");
            tls.init(null, new TrustManager[]{verifier}, null);
            connection.setSSLSocketFactory(tls.getSocketFactory());
            // Syncthing's self-signed GUI certificate may name neither localhost nor the loopback IP.
            connection.setHostnameVerifier((host, session) -> {
                try {
                    X509Certificate leaf = (X509Certificate)session.getPeerCertificates()[0];
                    verifier.checkServerTrusted(new X509Certificate[]{leaf}, leaf.getPublicKey().getAlgorithm());
                    return true;
                } catch (javax.net.ssl.SSLPeerUnverifiedException | CertificateException invalid) { return false; }
            });
        } catch (GeneralSecurityException error) { throw new IOException("certificate", error); }
    }
}
