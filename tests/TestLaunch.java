import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import android.app.Activity;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TestLaunch {
    @Test
    public void launchAllTabs() {
        Activity splash = Robolectric.buildActivity(com.zaid.vdl.SplashActivity.class).setup().get();
        System.out.println("SPLASH OK");
        com.zaid.vdl.MainActivity main = Robolectric.buildActivity(com.zaid.vdl.MainActivity.class).setup().get();
        System.out.println("MAIN OK");
        for (int i = 0; i < 4; i++) {
            main.select(i);
            System.out.println("TAB " + i + " OK");
        }
        try {
            Class.forName("com.zaid.vdl.SitesActivity");
            Robolectric.buildActivity(com.zaid.vdl.SitesActivity.class).setup().get();
            System.out.println("SITES OK");
        } catch (ClassNotFoundException e) {
            System.out.println("SITES skipped (not in this build)");
        }
    }
}
