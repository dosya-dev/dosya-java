package dev.dosya.sdk.internal;

/** Entry point for {@link SdkLogTest#theClientStartsWithoutSlf4jOnTheClasspath()}. */
public final class NoSlf4jProbe {
    private NoSlf4jProbe() {}

    public static void main(String[] args) throws Exception {
        boolean present;
        try {
            Class.forName("org.slf4j.LoggerFactory");
            present = true;
        } catch (ClassNotFoundException e) {
            present = false;
        }
        System.out.println("slf4j=" + (present ? "present" : "absent"));
        dev.dosya.sdk.DosyaClient client = new dev.dosya.sdk.DosyaClient("dos_dummy");
        // Exercise the logging paths too: a warning-level retry log and a debug line.
        SdkLog.forClass(NoSlf4jProbe.class).warn("probe {}", 1);
        SdkLog.forClass(NoSlf4jProbe.class).debug("probe {}", 2);
        System.out.println(client != null ? "client=ok" : "client=null");
    }
}
