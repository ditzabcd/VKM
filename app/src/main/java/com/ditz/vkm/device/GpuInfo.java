package com.ditz.vkm.device;

import com.ditz.vkm.sysfs.NodeAccess;
import com.ditz.vkm.sysfs.NodeSpec;
import com.ditz.vkm.util.Fmt;
import com.ditz.vkm.util.ProcFiles;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** GPU description plus the mutable runtime values refreshed by monitoring. */
public final class GpuInfo {

    public boolean supported;
    public String name = "";
    public String source = "";
    public long currentHz;
    public long minHz;
    public long maxHz;
    public final List<Long> freqsHz = new ArrayList<>();
    public double loadPercent = -1;
    public NodeSpec governorSpec;
    public NodeSpec minSpec;
    public NodeSpec maxSpec;

    public String currentText() {
        return currentHz > 0 ? Fmt.hz(currentHz) : "—";
    }
}
