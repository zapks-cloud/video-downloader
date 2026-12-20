import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TestSites {
    @Test
    public void sitesScreenAndConfig() {
        com.zaid.vdl.SiteConfig.load(RuntimeEnvironment.getApplication());
        int sites = com.zaid.vdl.SiteConfig.all().size();
        int cats = com.zaid.vdl.SiteConfig.categories().size();
        System.out.println("SITES=" + sites + " CATS=" + cats);
        if (sites < 100 || cats < 8) throw new IllegalStateException("config not loaded");

        com.zaid.vdl.SiteConfig.Site yt = com.zaid.vdl.SiteConfig.match("https://youtu.be/abc123");
        System.out.println("youtube -> " + (yt == null ? "null" : yt.name + "/" + yt.status));
        if (yt == null || !com.zaid.vdl.SiteConfig.UNSUPPORTED.equals(yt.status))
            throw new IllegalStateException("youtube must be marked unsupported");

        com.zaid.vdl.SiteConfig.Site nf = com.zaid.vdl.SiteConfig.match("https://www.netflix.com/watch/1");
        System.out.println("netflix -> " + (nf == null ? "null" : nf.name + "/" + nf.status));
        if (nf == null || !com.zaid.vdl.SiteConfig.DRM.equals(nf.status))
            throw new IllegalStateException("netflix must be drm");

        com.zaid.vdl.SiteConfig.Site pd = com.zaid.vdl.SiteConfig.match("https://pixeldrain.com/u/abcd1234");
        System.out.println("pixeldrain -> " + (pd == null ? "null" : pd.name + "/" + pd.status));
        if (pd == null || !com.zaid.vdl.SiteConfig.DIRECT.equals(pd.status))
            throw new IllegalStateException("pixeldrain must be direct");

        String direct = com.zaid.vdl.Pixeldrain.directUrl("https://pixeldrain.com/u/abcd1234");
        System.out.println("pd direct -> " + direct);
        if (!direct.equals("https://pixeldrain.com/api/file/abcd1234")) throw new IllegalStateException("bad direct url");
        if (!com.zaid.vdl.Pixeldrain.isList("https://pixeldrain.com/l/xyz")) throw new IllegalStateException("list not detected");
        if (com.zaid.vdl.Pixeldrain.isList("https://pixeldrain.com/u/xyz")) throw new IllegalStateException("file detected as list");
        String limit = com.zaid.vdl.Pixeldrain.limitMessage(429);
        System.out.println("limit -> " + limit);
        if (!limit.contains("حد النقل")) throw new IllegalStateException("no limit message");

        com.zaid.vdl.SiteConfig.Site mp4 = com.zaid.vdl.SiteConfig.match("https://cdn.example.com/v/clip.mp4");
        System.out.println("mp4 -> " + (mp4 == null ? "null" : mp4.name + "/" + mp4.status));
        if (mp4 == null || !com.zaid.vdl.SiteConfig.DIRECT.equals(mp4.status))
            throw new IllegalStateException("direct file must be direct");

        Robolectric.buildActivity(com.zaid.vdl.SitesActivity.class).setup().get();
        System.out.println("SITES SCREEN OK");
    }
}
