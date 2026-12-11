package com.airtribe.meditrack.config;

import com.airtribe.meditrack.constants.Constants;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;

/**
 * Application configuration, created once when the class is loaded (<b>eager Singleton</b>).
 *
 * <p>The {@code static} block runs exactly once, when the JVM initialises this class, and creates the
 * only instance. The JVM makes class initialisation thread-safe, so {@link #getInstance()} needs no
 * locking. Compare with {@link com.airtribe.meditrack.util.IdGenerator}, which is a <i>lazy</i>
 * Singleton created on first use.</p>
 *
 * <p>Values can be changed at start-up with system properties, for example
 * {@code java -Dmeditrack.dataDir=backup -cp out com.airtribe.meditrack.Main}.</p>
 */
public final class AppConfig {

    /** The only instance. Assigned in the static block below. */
    private static final AppConfig INSTANCE;

    static {
        String clinicName = System.getProperty("meditrack.clinicName", "MediTrack Clinic");
        String dataDir = System.getProperty("meditrack.dataDir", Constants.DEFAULT_DATA_DIR);
        INSTANCE = new AppConfig(clinicName, Paths.get(dataDir));
    }

    private final String clinicName;
    private final Path dataDirectory;
    private final LocalDateTime loadedAt;

    private AppConfig(String clinicName, Path dataDirectory) {
        this.clinicName = clinicName;
        this.dataDirectory = dataDirectory;
        this.loadedAt = LocalDateTime.now();
    }

    /**
     * Returns the only configuration object.
     *
     * @return the configuration
     */
    public static AppConfig getInstance() {
        return INSTANCE;
    }

    /** {@return the clinic name shown in the banner} */
    public String getClinicName() {
        return clinicName;
    }

    /** {@return the folder the CSV files are saved in} */
    public Path getDataDirectory() {
        return dataDirectory;
    }

    /** {@return the file the Java serialization snapshot is saved in} */
    public Path getSnapshotFile() {
        return dataDirectory.resolve(Constants.SNAPSHOT_FILE);
    }

    /** {@return when the static block created this object} */
    public LocalDateTime getLoadedAt() {
        return loadedAt;
    }
}
