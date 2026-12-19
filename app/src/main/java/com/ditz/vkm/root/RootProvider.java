package com.ditz.vkm.root;

/** Known root providers, detected from on-device evidence only. */
public enum RootProvider {
    KERNELSU_NEXT("KernelSU Next"),
    KERNELSU("KernelSU"),
    MAGISK("Magisk"),
    APATCH("APatch"),
    UNKNOWN("Unknown root"),
    NONE("No root");

    public final String label;

    RootProvider(String label) {
        this.label = label;
    }
}
