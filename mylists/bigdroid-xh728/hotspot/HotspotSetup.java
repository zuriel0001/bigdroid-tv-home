import android.net.wifi.SoftApConfiguration;
import android.os.IBinder;

import java.lang.reflect.InvocationTargetException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/** Run by set-hotspot.ps1 on the TV as the ADB shell: reads name, password and keep/auto from a file, saves them.
 *  Or "band 5" / "band 2": 5 GHz on channel 40 (never a radar channel; the radio is shared with the box's own Wi-Fi), or 2.4 GHz.
 *  Or "unused keep" / "unused off": stay on, or switch off after ten minutes, while no device is connected. */
public class HotspotSetup {
    public static void main(String[] a) throws Exception {
        try {
            IBinder b = (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "wifi");
            Object wifi = Class.forName("android.net.wifi.IWifiManager$Stub").getMethod("asInterface", IBinder.class).invoke(null, b);
            Class<?> api = Class.forName("android.net.wifi.IWifiManager");
            Class<?> conf = SoftApConfiguration.class;
            Class<?> maker = Class.forName("android.net.wifi.SoftApConfiguration$Builder");
            if (a.length > 0) {
                boolean band = "band".equals(a[0]);
                boolean unused = "unused".equals(a[0]);
                List<String> in = band || unused ? null : Files.readAllLines(Paths.get(a[0]), StandardCharsets.UTF_8);
                Object now = api.getMethod("getSoftApConfiguration").invoke(wifi);
                Object m = maker.getConstructor(conf).newInstance(now);
                if (unused) {
                    maker.getMethod("setAutoShutdownEnabled", boolean.class).invoke(m, !"keep".equals(a[1]));
                } else if (band && "5".equals(a[1])) {
                    maker.getMethod("setChannel", int.class, int.class).invoke(m, 40, 2);
                } else if (band) {
                    maker.getMethod("setBand", int.class).invoke(m, 1);
                } else {
                maker.getMethod("setSsid", String.class).invoke(m, in.get(0));
                maker.getMethod("setPassphrase", String.class, int.class).invoke(m, in.get(1), SoftApConfiguration.SECURITY_TYPE_WPA2_PSK);
                maker.getMethod("setAutoShutdownEnabled", boolean.class).invoke(m, !"keep".equals(in.get(2)));
                }
                Object ok = api.getMethod("setSoftApConfiguration", conf, String.class)
                        .invoke(wifi, maker.getMethod("build").invoke(m), "com.android.shell");
                if (!Boolean.TRUE.equals(ok)) throw new IllegalStateException("the TV refused the settings");
            }
            SoftApConfiguration c = (SoftApConfiguration) api.getMethod("getSoftApConfiguration").invoke(wifi);
            System.out.println("HOTSPOT name=" + c.getSsid() + " security=" + (c.getSecurityType() == 1 ? "WPA2" : c.getSecurityType())
                    + " band=" + ((Integer) conf.getMethod("getBand").invoke(c) == 2 ? "5GHz" : "2.4GHz")
                    + " switches-off-when-unused=" + conf.getMethod("isAutoShutdownEnabled").invoke(c));
        } catch (InvocationTargetException e) {
            System.out.println("FAILED " + e.getCause());
        } catch (Exception e) {
            System.out.println("FAILED " + e);
        }
    }
}
