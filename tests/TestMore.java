import android.app.Activity;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TestMore {
    @Test
    public void inflateEveryLayout() {
        Context ctx = RuntimeEnvironment.getApplication();
        LayoutInflater li = LayoutInflater.from(ctx);
        String[] names = {"activity_main","activity_splash","activity_lock","activity_player","activity_update",
                "activity_web_extract","activity_sites","dialog_preview","item_download","item_media","item_video",
                "view_downloads","view_home","view_library","view_settings"};
        int bad = 0;
        for (String n : names) {
            int id = ctx.getResources().getIdentifier(n, "layout", "com.zaid.vdl");
            if (id == 0) { System.out.println("MISSING " + n); bad++; continue; }
            try {
                View v = li.inflate(id, new FrameLayout(ctx), false);
                System.out.println("OK " + n + " -> " + v.getClass().getSimpleName());
            } catch (Throwable t) {
                bad++;
                System.out.println("FAIL " + n + " :: " + t);
                t.printStackTrace(System.out);
            }
        }
        System.out.println("BAD=" + bad);
    }

    @Test
    public void ringViewStates() {
        Context ctx = RuntimeEnvironment.getApplication();
        com.zaid.vdl.RingView r = new com.zaid.vdl.RingView(ctx, null);
        for (int s : new int[]{com.zaid.vdl.DownloadItem.RUNNING, com.zaid.vdl.DownloadItem.PAUSED,
                com.zaid.vdl.DownloadItem.DONE, com.zaid.vdl.DownloadItem.FAILED}) {
            r.setState(s);
            r.setPercent(50);
            r.measure(View.MeasureSpec.makeMeasureSpec(108, View.MeasureSpec.EXACTLY),
                      View.MeasureSpec.makeMeasureSpec(108, View.MeasureSpec.EXACTLY));
            r.layout(0, 0, 108, 108);
            android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(108, 108, android.graphics.Bitmap.Config.ARGB_8888);
            r.draw(new android.graphics.Canvas(bmp));
            System.out.println("RING state " + s + " OK");
        }
    }
}
