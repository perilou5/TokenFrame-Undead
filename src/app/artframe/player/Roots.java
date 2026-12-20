package app.artframe.player;

import java.io.*;
import java.security.KeyStore;
import java.security.cert.*;
import javax.net.ssl.*;

/** Old displays miss newer certificate authorities, so secure sites fail on them. This adds those authorities; checking stays on. */
class Roots {
    static void install(InputStream pem) throws Exception {
        HttpsURLConnection.setDefaultSSLSocketFactory(factory(pem));
    }
    static SSLSocketFactory factory(InputStream pem) throws Exception {
        KeyStore all = KeyStore.getInstance(KeyStore.getDefaultType());
        all.load(null, null);
        int n = 0;
        TrustManagerFactory sys = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        sys.init((KeyStore) null);
        for (TrustManager t : sys.getTrustManagers()) if (t instanceof X509TrustManager)
            for (X509Certificate c : ((X509TrustManager) t).getAcceptedIssuers()) all.setCertificateEntry("s" + n++, c);
        try { for (Certificate c : CertificateFactory.getInstance("X.509").generateCertificates(pem)) all.setCertificateEntry("b" + n++, c); }
        finally { pem.close(); }
        TrustManagerFactory f = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        f.init(all);
        SSLContext x = SSLContext.getInstance("TLS");
        x.init(null, f.getTrustManagers(), null);
        return x.getSocketFactory();
    }
}
