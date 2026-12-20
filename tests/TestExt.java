import android.app.Activity;
import android.content.Intent;
import com.sun.net.httpserver.HttpServer;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import java.io.File;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.Random;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TestExt {

    @Test
    public void captureBrowser() {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), com.zaid.vdl.WebExtractActivity.class);
        i.putExtra(com.zaid.vdl.WebExtractActivity.EXTRA_URL, "https://example.com/video");
        Activity a = Robolectric.buildActivity(com.zaid.vdl.WebExtractActivity.class, i).setup().get();
        System.out.println("CAPTURE OK");
    }

    @Test
    public void directMp4Download() throws Exception {
        final byte[] payload = new byte[300 * 1024];
        new Random(7).nextBytes(payload);
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/test.mp4", ex -> {
            ex.getResponseHeaders().add("Content-Type", "video/mp4");
            ex.sendResponseHeaders(200, payload.length);
            OutputStream os = ex.getResponseBody();
            os.write(payload);
            os.close();
        });
        server.start();
        int port = server.getAddress().getPort();
        System.out.println("server on " + port);

        com.zaid.vdl.DownloadItem it = new com.zaid.vdl.DownloadItem();
        it.url = "http://127.0.0.1:" + port + "/test.mp4";
        it.title = "test clip";
        it.mime = "video/mp4";
        it.src = "";
        com.zaid.vdl.DownloadManagerX.get().enqueue(it);
        System.out.println("enqueued id=" + it.id);

        long deadline = System.currentTimeMillis() + 60000;
        com.zaid.vdl.DownloadItem cur = null;
        while (System.currentTimeMillis() < deadline) {
            cur = com.zaid.vdl.Db.get().get(it.id);
            if (cur != null && (cur.status == com.zaid.vdl.DownloadItem.DONE || cur.status == com.zaid.vdl.DownloadItem.FAILED)) break;
            Thread.sleep(200);
        }
        server.stop(0);
        if (cur == null) { System.out.println("DOWNLOAD NULL ITEM"); return; }
        System.out.println("status=" + cur.status + " done=" + cur.done + " total=" + cur.total + " err=" + cur.error + " path=" + cur.path);
        if (cur.status == com.zaid.vdl.DownloadItem.DONE) {
            File out = new File(cur.path);
            System.out.println("file exists=" + out.exists() + " size=" + (out.exists() ? out.length() : -1) + " expected=" + payload.length);
        }
    }
}
