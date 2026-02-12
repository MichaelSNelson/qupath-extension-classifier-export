package qupath.ext.classifierexport.export;

import java.io.File;

import qupath.lib.common.GeneralTools;

/**
 * Immutable configuration for an overlay export operation.
 * <p>
 * Supports two modes: exporting with a pixel classifier overlay, or
 * exporting with object overlays (annotations and/or detections) only.
 */
public class ExportConfig {

    /**
     * The export mode: classifier overlay or object overlay.
     */
    public enum ExportMode {
        /** Export with a pixel classifier overlay rendered on top. */
        CLASSIFIER_OVERLAY,
        /** Export with object overlays (annotations/detections) only. */
        OBJECT_OVERLAY
    }

    /**
     * Supported output image formats.
     */
    public enum OutputFormat {
        PNG("png"),
        TIFF("tif");

        private final String extension;

        OutputFormat(String extension) {
            this.extension = extension;
        }

        public String getExtension() {
            return extension;
        }

        @Override
        public String toString() {
            return name();
        }
    }

    private final ExportMode exportMode;
    private final String classifierName;
    private final double overlayOpacity;
    private final double downsample;
    private final OutputFormat format;
    private final File outputDirectory;
    private final boolean includeAnnotations;
    private final boolean includeDetections;
    private final boolean addToWorkflow;

    private ExportConfig(Builder builder) {
        this.exportMode = builder.exportMode;
        this.classifierName = builder.classifierName;
        this.overlayOpacity = builder.overlayOpacity;
        this.downsample = builder.downsample;
        this.format = builder.format;
        this.outputDirectory = builder.outputDirectory;
        this.includeAnnotations = builder.includeAnnotations;
        this.includeDetections = builder.includeDetections;
        this.addToWorkflow = builder.addToWorkflow;
    }

    public ExportMode getExportMode() {
        return exportMode;
    }

    public String getClassifierName() {
        return classifierName;
    }

    public double getOverlayOpacity() {
        return overlayOpacity;
    }

    public double getDownsample() {
        return downsample;
    }

    public OutputFormat getFormat() {
        return format;
    }

    public File getOutputDirectory() {
        return outputDirectory;
    }

    public boolean isIncludeAnnotations() {
        return includeAnnotations;
    }

    public boolean isIncludeDetections() {
        return includeDetections;
    }

    public boolean isAddToWorkflow() {
        return addToWorkflow;
    }

    /**
     * Generates a sanitized output filename for a given image entry name.
     *
     * @param entryName the project image entry name
     * @return sanitized filename with appropriate extension
     */
    public String buildOutputFilename(String entryName) {
        String sanitized = GeneralTools.stripInvalidFilenameChars(entryName);
        if (sanitized == null || sanitized.isBlank()) {
            sanitized = "unnamed";
        }
        return sanitized + "." + format.getExtension();
    }

    /**
     * Builder for creating {@link ExportConfig} instances.
     */
    public static class Builder {

        private ExportMode exportMode = ExportMode.CLASSIFIER_OVERLAY;
        private String classifierName;
        private double overlayOpacity = 0.5;
        private double downsample = 4.0;
        private OutputFormat format = OutputFormat.PNG;
        private File outputDirectory;
        private boolean includeAnnotations = false;
        private boolean includeDetections = true;
        private boolean addToWorkflow = true;

        public Builder exportMode(ExportMode mode) {
            this.exportMode = mode;
            return this;
        }

        public Builder classifierName(String name) {
            this.classifierName = name;
            return this;
        }

        public Builder overlayOpacity(double opacity) {
            this.overlayOpacity = GeneralTools.clipValue(opacity, 0.0, 1.0);
            return this;
        }

        public Builder downsample(double ds) {
            this.downsample = ds;
            return this;
        }

        public Builder format(OutputFormat fmt) {
            this.format = fmt;
            return this;
        }

        public Builder outputDirectory(File dir) {
            this.outputDirectory = dir;
            return this;
        }

        public Builder includeAnnotations(boolean include) {
            this.includeAnnotations = include;
            return this;
        }

        public Builder includeDetections(boolean include) {
            this.includeDetections = include;
            return this;
        }

        public Builder addToWorkflow(boolean add) {
            this.addToWorkflow = add;
            return this;
        }

        /**
         * Build the export configuration, validating required fields.
         *
         * @return a new ExportConfig
         * @throws IllegalArgumentException if required fields are missing or invalid
         */
        public ExportConfig build() {
            if (exportMode == ExportMode.CLASSIFIER_OVERLAY) {
                if (classifierName == null || classifierName.isBlank()) {
                    throw new IllegalArgumentException("Classifier name is required");
                }
            } else if (exportMode == ExportMode.OBJECT_OVERLAY) {
                if (!includeAnnotations && !includeDetections) {
                    throw new IllegalArgumentException(
                            "At least one object type (annotations or detections) must be selected");
                }
            }
            if (outputDirectory == null) {
                throw new IllegalArgumentException("Output directory is required");
            }
            if (downsample < 1.0) {
                throw new IllegalArgumentException("Downsample must be >= 1.0");
            }
            if (format == null) {
                throw new IllegalArgumentException("Output format is required");
            }
            return new ExportConfig(this);
        }
    }
}
