package org.levimc.launcher.preloader;

import androidx.annotation.Keep;

/**
 * Maps a native dependency into the process without invoking its JNI_OnLoad.
 */
@Keep
public final class NativeMapper {
    static {
        System.loadLibrary("leviworld");
    }

    private NativeMapper() {
    }

    /**
     * Maps a library globally with RTLD_NOW | RTLD_GLOBAL.
     *
     * @return null on success, or the linker's error message.
     */
    @Keep
    public static String dlopenGlobal(String absolutePath) {
        return nativeDlopenGlobal(absolutePath);
    }

    private static native String nativeDlopenGlobal(String absolutePath);
}
