package com.ditz.vkm.device;

import android.content.Context;

import com.ditz.vkm.sysfs.NodeAccess;
import com.ditz.vkm.sysfs.NodeSpec;
import com.ditz.vkm.sysfs.RootNodeAccess;

import java.util.ArrayList;
import java.util.List;

/**
 * Process wide device state. Static discovery runs once; dynamic values are
 * refreshed by the screen that is visible, never by a background worker.
 */
public final class DeviceRepository {

    private static volatile DeviceRepository instance;

    public final NodeAccess access;
    public final DeviceInfo info;
    public final List<CpuCluster> clusters;
    public final GpuInfo gpu;
    public final List<NodeSpec> memorySpecs;
    public final List<IoManager.Device> ioDevices;
    public final CpuLoad load = new CpuLoad();

    private final Context context;

    private DeviceRepository(Context context) {
        this.context = context.getApplicationContext();
        this.access = new RootNodeAccess();
        this.info = DeviceInfo.read();
        this.clusters = CpuCluster.discover(access);
        this.gpu = GpuManager.discover(access);
        this.memorySpecs = MemoryManager.specs(access);
        this.ioDevices = IoManager.devices(access);
        refresh();
    }

    /** @return the already initialised repository, or null before discovery. */
    public static DeviceRepository peek() {
        return instance;
    }

    public static DeviceRepository get(Context context) {
        DeviceRepository local = instance;
        if (local == null) {
            synchronized (DeviceRepository.class) {
                local = instance;
                if (local == null) {
                    local = new DeviceRepository(context);
                    instance = local;
                }
            }
        }
        return local;
    }

    /** Dynamic refresh used by visible screens only. */
    public void refresh() {
        for (CpuCluster cluster : clusters) {
            cluster.refresh(access);
        }
        // ponytail: GPU re-probe per visible tick (~6 stat calls); add a watch list
        // if a device ever shows measurable cost.
        GpuInfo rediscovered = GpuManager.discover(access);
        gpu.supported = rediscovered.supported;
        gpu.name = rediscovered.name;
        gpu.source = rediscovered.source;
        gpu.currentHz = rediscovered.currentHz;
        gpu.minHz = rediscovered.minHz;
        gpu.maxHz = rediscovered.maxHz;
        gpu.loadPercent = rediscovered.loadPercent;
        gpu.freqsHz.clear();
        gpu.freqsHz.addAll(rediscovered.freqsHz);
        gpu.governorSpec = rediscovered.governorSpec;
        gpu.minSpec = rediscovered.minSpec;
        gpu.maxSpec = rediscovered.maxSpec;
        load.sample();
    }

    public Context context() {
        return context;
    }

    public List<NodeSpec> settingSpecs() {
        List<NodeSpec> specs = new ArrayList<>();
        for (CpuCluster cluster : clusters) {
            if (cluster.governorSpec != null) {
                specs.add(cluster.governorSpec);
            }
            if (cluster.minSpec != null) {
                specs.add(cluster.minSpec);
            }
            if (cluster.maxSpec != null) {
                specs.add(cluster.maxSpec);
            }
        }
        if (gpu.governorSpec != null) {
            specs.add(gpu.governorSpec);
        }
        if (gpu.minSpec != null) {
            specs.add(gpu.minSpec);
        }
        if (gpu.maxSpec != null) {
            specs.add(gpu.maxSpec);
        }
        specs.addAll(memorySpecs);
        for (IoManager.Device device : ioDevices) {
            if (device.schedulerSpec != null) {
                specs.add(device.schedulerSpec);
            }
            if (device.readAheadSpec != null) {
                specs.add(device.readAheadSpec);
            }
        }
        return specs;
    }
}
