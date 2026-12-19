package com.ditz.vkm.profiles;

import com.ditz.vkm.device.CpuCluster;
import com.ditz.vkm.device.DeviceRepository;
import com.ditz.vkm.device.GpuInfo;
import com.ditz.vkm.sysfs.NodeSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * Built-in profiles are generated from values the device itself reported.
 * When a preferred governor is absent the setting is left out, never invented.
 */
public final class ProfileFactory {

    private ProfileFactory() {
    }

    public static List<Profile> builtins(DeviceRepository repository) {
        List<Profile> profiles = new ArrayList<>();
        profiles.add(capture("Default", repository));
        profiles.add(performance(repository));
        profiles.add(balanced(repository));
        profiles.add(battery(repository));
        return profiles;
    }

    private static Profile capture(String name, DeviceRepository repository) {
        Profile profile = new Profile(name);
        profile.source = "device";
        for (NodeSpec spec : repository.settingSpecs()) {
            String value = repository.access.read(spec.path);
            if (value != null && spec.allows(value)) {
                profile.values.put(spec.path, value);
            }
        }
        return profile;
    }

    private static Profile performance(DeviceRepository repository) {
        Profile profile = new Profile("Performance");
        profile.source = "builtin";
        for (CpuCluster cluster : repository.clusters) {
            if (cluster.maxSpec != null && !cluster.freqsKhz.isEmpty()) {
                put(profile, cluster.maxSpec, lowestOrHighest(cluster, false));
            }
            if (cluster.governorSpec != null) {
                putIfPresent(profile, cluster.governorSpec,
                        cluster.governorSpec.allowed, "performance", "interactive");
            }
        }
        GpuInfo gpu = repository.gpu;
        if (gpu.supported && gpu.maxSpec != null && !gpu.freqsHz.isEmpty()) {
            put(profile, gpu.maxSpec, String.valueOf(gpu.freqsHz.get(gpu.freqsHz.size() - 1)));
        }
        if (gpu.governorSpec != null) {
            putIfPresent(profile, gpu.governorSpec, gpu.governorSpec.allowed,
                    "performance", "simple_ondemand");
        }
        return profile;
    }

    private static Profile balanced(DeviceRepository repository) {
        Profile profile = new Profile("Balanced");
        profile.source = "builtin";
        for (CpuCluster cluster : repository.clusters) {
            if (cluster.maxSpec != null) {
                put(profile, cluster.maxSpec, lowestOrHighest(cluster, false));
            }
            if (cluster.minSpec != null) {
                put(profile, cluster.minSpec, lowestOrHighest(cluster, true));
            }
            if (cluster.governorSpec != null) {
                putIfPresent(profile, cluster.governorSpec, cluster.governorSpec.allowed,
                        "schedutil", "interactive", "ondemand");
            }
        }
        return profile;
    }

    private static Profile battery(DeviceRepository repository) {
        Profile profile = new Profile("Battery");
        profile.source = "builtin";
        for (CpuCluster cluster : repository.clusters) {
            if (cluster.maxSpec != null) {
                long lowest = lowestOrHighestValue(cluster, true);
                long secondLowest = cluster.freqsKhz.size() > 1 ? cluster.freqsKhz.get(1) : lowest;
                put(profile, cluster.maxSpec, String.valueOf(secondLowest));
            }
            if (cluster.minSpec != null) {
                put(profile, cluster.minSpec, lowestOrHighest(cluster, true));
            }
            if (cluster.governorSpec != null) {
                putIfPresent(profile, cluster.governorSpec, cluster.governorSpec.allowed,
                        "powersave", "conservative", "schedutil");
            }
        }
        return profile;
    }

    private static String lowestOrHighest(CpuCluster cluster, boolean lowest) {
        return String.valueOf(lowestOrHighestValue(cluster, lowest));
    }

    private static long lowestOrHighestValue(CpuCluster cluster, boolean lowest) {
        return lowest ? cluster.freqsKhz.get(0) : cluster.freqsKhz.get(cluster.freqsKhz.size() - 1);
    }

    private static void putIfPresent(Profile profile, NodeSpec spec, List<String> allowed,
                                     String... preferred) {
        for (String candidate : preferred) {
            if (allowed.contains(candidate)) {
                put(profile, spec, candidate);
                return;
            }
        }
    }

    private static void put(Profile profile, NodeSpec spec, String value) {
        if (spec.validate(value) == null) {
            profile.values.put(spec.path, value);
        }
    }
}
