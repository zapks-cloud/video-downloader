import android.content.ComponentName;
import android.content.Intent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowApplication;
import java.io.File;
import java.util.Random;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TestPlayer {
    @Test
    public void playerScreenWithRealBinder() throws Exception {
        File f = new File(RuntimeEnvironment.getApplication().getFilesDir(), "sample.mp4");
        byte[] junk = new byte[8192];
        new Random(1).nextBytes(junk);
        java.io.FileOutputStream fo = new java.io.FileOutputStream(f);
        fo.write(junk); fo.close();

        com.zaid.vdl.PlaybackService svc = Robolectric.buildService(com.zaid.vdl.PlaybackService.class).create().get();
        android.os.IBinder binder = svc.onBind(new Intent());
        System.out.println("binder=" + binder);
        ShadowApplication app = Shadows.shadowOf(RuntimeEnvironment.getApplication());
        app.setComponentNameAndServiceForBindService(
                new ComponentName(RuntimeEnvironment.getApplication().getPackageName(),
                        com.zaid.vdl.PlaybackService.class.getName()), binder);

        Intent i = new Intent(RuntimeEnvironment.getApplication(), com.zaid.vdl.PlayerActivity.class);
        i.putExtra("paths", new String[]{f.getAbsolutePath()});
        i.putExtra("ids", new long[]{1L});
        i.putExtra("index", 0);
        i.putExtra("pos", 0L);
        org.robolectric.android.controller.ActivityController<com.zaid.vdl.PlayerActivity> c =
                Robolectric.buildActivity(com.zaid.vdl.PlayerActivity.class, i).setup();
        System.out.println("PLAYER OK created");
        c.pause();
        c.stop();
        System.out.println("PLAYER OK paused+stopped");
    }
}
