package com.ditz.vkm.device;

import android.os.Build;

import com.ditz.vkm.root.RootManager;
import com.ditz.vkm.util.Fmt;
import com.ditz.vkm.util.ProcFiles;

import java.io.File;

/** Static device and kernel identity. Read once, cheap to keep. */
public final class DeviceInfo {

    public final String manufacturer;
    public final String model;
    public final String device;
    public final String hardware;
    public final String soc;
    public final String abi;
    public final String kernelRelease;
    public final String kernelBuild;
    public final String androidRelease;
    public final String sdk;
    public final String securityPatch;
    public final boolean kernelConfigAvailable;
    public final String selinux;
    public final String rootProvider;
    public final String rootVersion;
    public final boolean rooted;

    private DeviceInfo(String manufacturer, String model, String device, String hardware,
                       String soc, String abi, String kernelRelease, String kernelBuild,
                       String androidRelease, String sdk, String securityPatch,
                       boolean kernelConfigAvailable, String selinux, String rootProvider,
                       String rootVersion, boolean rooted) {
        this.manufacturer = manufacturer;
        this.model = model;
        this.device = device;
        this.hardware = hardware;
        this.soc = soc;
        this.abi = abi;
        this.kernelRelease = kernelRelease;
        this.kernelBuild = kernelBuild;
        this.androidRelease = androidRelease;
        this.sdk = sdk;
        this.securityPatch = securityPatch;
        this.kernelConfigAvailable = kernelConfigAvailable;
        this.selinux = selinux;
        this.rootProvider = rootProvider;
        this.rootVersion = rootVersion;
        this.rooted = rooted;
    }

    public static DeviceInfo read() {
        RootManager root = RootManager.get();
        boolean rooted = root.isAvailable();
        String selinux = "unknown";
        File enforce = new File("/sys/fs/selinux/enforce");
        if (enforce.canRead()) {
            String raw = ProcFiles.firstLine("/sys/fs/selinux/enforce");
            if (raw != null) {
                selinux = "1".equals(raw.trim()) ? "Enforcing" : "Permissive";
            }
        }
        String release = System.getProperty("os.version");
        if (release == null || release.trim().isEmpty()) {
            release = "—";
        }
        String soc = Build.VERSION.SDK_INT >= 31 ? Build.SOC_MODEL : null;
        if (soc == null || soc.trim().isEmpty() || "unknown".equalsIgnoreCase(soc)) {
            soc = "—";
        }
        return new DeviceInfo(
                Fmt.orUnknown(Build.MANUFACTURER),
                Fmt.orUnknown(Build.MODEL),
                Fmt.orUnknown(Build.DEVICE),
                Fmt.orUnknown(Build.HARDWARE),
                soc,
                Fmt.orUnknown(Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : ""),
                release,
                Fmt.orUnknown(ProcFiles.firstLine("/proc/version")),
                Fmt.orUnknown(Build.VERSION.RELEASE),
                String.valueOf(Build.VERSION.SDK_INT),
                Fmt.orUnknown(Build.VERSION.SECURITY_PATCH),
                new File("/proc/config.gz").canRead() || new File("/boot/config").canRead(),
                selinux,
                root.provider().label,
                Fmt.orUnknown(root.providerVersion()),
                rooted);
    }

    public String oneLine() {
        return manufacturer + " " + model + " · Android " + androidRelease
                + " (SDK " + sdk + ") · " + kernelRelease;
    }
}
