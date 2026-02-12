package qupath.ext.classifierexport.preferences;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.StringProperty;
import qupath.lib.gui.prefs.PathPrefs;

/**
 * Persistent preferences for the Classifier Export extension.
 * <p>
 * All settings are automatically persisted across QuPath sessions using
 * QuPath's preference system. Values are restored when the extension loads.
 */
public class ExportPreferences {

    private static final Logger logger = LoggerFactory.getLogger(ExportPreferences.class);

    private static final String PREFIX = "classifierExport.";

    // Preference properties - created at class load time
    private static final StringProperty classifierName =
            PathPrefs.createPersistentPreference(PREFIX + "classifierName", "");

    private static final DoubleProperty overlayOpacity =
            PathPrefs.createPersistentPreference(PREFIX + "overlayOpacity", 0.5);

    private static final DoubleProperty downsample =
            PathPrefs.createPersistentPreference(PREFIX + "downsample", 4.0);

    private static final StringProperty outputFormat =
            PathPrefs.createPersistentPreference(PREFIX + "outputFormat", "PNG");

    private static final StringProperty outputDirectory =
            PathPrefs.createPersistentPreference(PREFIX + "outputDirectory", "");

    private static final BooleanProperty includeAnnotations =
            PathPrefs.createPersistentPreference(PREFIX + "includeAnnotations", false);

    private static final StringProperty exportMode =
            PathPrefs.createPersistentPreference(PREFIX + "exportMode", "CLASSIFIER_OVERLAY");

    private static final BooleanProperty includeDetections =
            PathPrefs.createPersistentPreference(PREFIX + "includeDetections", true);

    private static final BooleanProperty addToWorkflow =
            PathPrefs.createPersistentPreference(PREFIX + "addToWorkflow", true);

    private ExportPreferences() {
        // Utility class
    }

    // --- Property accessors (for UI binding) ---

    public static StringProperty classifierNameProperty() {
        return classifierName;
    }

    public static DoubleProperty overlayOpacityProperty() {
        return overlayOpacity;
    }

    public static DoubleProperty downsampleProperty() {
        return downsample;
    }

    public static StringProperty outputFormatProperty() {
        return outputFormat;
    }

    public static StringProperty outputDirectoryProperty() {
        return outputDirectory;
    }

    public static BooleanProperty includeAnnotationsProperty() {
        return includeAnnotations;
    }

    public static StringProperty exportModeProperty() {
        return exportMode;
    }

    public static BooleanProperty includeDetectionsProperty() {
        return includeDetections;
    }

    public static BooleanProperty addToWorkflowProperty() {
        return addToWorkflow;
    }

    // --- Value getters ---

    public static String getClassifierName() {
        return classifierName.get();
    }

    public static double getOverlayOpacity() {
        return overlayOpacity.get();
    }

    public static double getDownsample() {
        return downsample.get();
    }

    public static String getOutputFormat() {
        return outputFormat.get();
    }

    public static String getOutputDirectory() {
        return outputDirectory.get();
    }

    public static boolean isIncludeAnnotations() {
        return includeAnnotations.get();
    }

    public static String getExportMode() {
        return exportMode.get();
    }

    public static boolean isIncludeDetections() {
        return includeDetections.get();
    }

    public static boolean isAddToWorkflow() {
        return addToWorkflow.get();
    }

    // --- Value setters ---

    public static void setClassifierName(String name) {
        classifierName.set(name != null ? name : "");
    }

    public static void setOverlayOpacity(double opacity) {
        overlayOpacity.set(opacity);
    }

    public static void setDownsample(double ds) {
        downsample.set(ds);
    }

    public static void setOutputFormat(String format) {
        outputFormat.set(format != null ? format : "PNG");
    }

    public static void setOutputDirectory(String dir) {
        outputDirectory.set(dir != null ? dir : "");
    }

    public static void setIncludeAnnotations(boolean include) {
        includeAnnotations.set(include);
    }

    public static void setExportMode(String mode) {
        exportMode.set(mode != null ? mode : "CLASSIFIER_OVERLAY");
    }

    public static void setIncludeDetections(boolean include) {
        includeDetections.set(include);
    }

    public static void setAddToWorkflow(boolean add) {
        addToWorkflow.set(add);
    }
}
