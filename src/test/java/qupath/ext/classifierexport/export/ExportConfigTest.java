package qupath.ext.classifierexport.export;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExportConfigTest {

    @TempDir
    File tempDir;

    @Test
    void testBuildValidConfig() {
        ExportConfig config = new ExportConfig.Builder()
                .classifierName("myClassifier")
                .overlayOpacity(0.75)
                .downsample(8.0)
                .format(ExportConfig.OutputFormat.TIFF)
                .outputDirectory(tempDir)
                .includeAnnotations(true)
                .addToWorkflow(false)
                .build();

        assertEquals("myClassifier", config.getClassifierName());
        assertEquals(0.75, config.getOverlayOpacity(), 0.001);
        assertEquals(8.0, config.getDownsample(), 0.001);
        assertEquals(ExportConfig.OutputFormat.TIFF, config.getFormat());
        assertEquals(tempDir, config.getOutputDirectory());
        assertTrue(config.isIncludeAnnotations());
        assertFalse(config.isAddToWorkflow());
    }

    @Test
    void testOpacityClipping() {
        ExportConfig config = new ExportConfig.Builder()
                .classifierName("test")
                .overlayOpacity(1.5)
                .outputDirectory(tempDir)
                .build();
        assertEquals(1.0, config.getOverlayOpacity(), 0.001);

        ExportConfig config2 = new ExportConfig.Builder()
                .classifierName("test")
                .overlayOpacity(-0.5)
                .outputDirectory(tempDir)
                .build();
        assertEquals(0.0, config2.getOverlayOpacity(), 0.001);
    }

    @Test
    void testNullClassifierNameThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new ExportConfig.Builder()
                        .outputDirectory(tempDir)
                        .build());
    }

    @Test
    void testBlankClassifierNameThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new ExportConfig.Builder()
                        .classifierName("   ")
                        .outputDirectory(tempDir)
                        .build());
    }

    @Test
    void testNullOutputDirectoryThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new ExportConfig.Builder()
                        .classifierName("test")
                        .build());
    }

    @Test
    void testDownsampleBelowOneThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new ExportConfig.Builder()
                        .classifierName("test")
                        .outputDirectory(tempDir)
                        .downsample(0.5)
                        .build());
    }

    @Test
    void testBuildOutputFilenamePng() {
        ExportConfig config = new ExportConfig.Builder()
                .classifierName("test")
                .format(ExportConfig.OutputFormat.PNG)
                .outputDirectory(tempDir)
                .build();

        assertEquals("my_image.png", config.buildOutputFilename("my_image"));
    }

    @Test
    void testBuildOutputFilenameTiff() {
        ExportConfig config = new ExportConfig.Builder()
                .classifierName("test")
                .format(ExportConfig.OutputFormat.TIFF)
                .outputDirectory(tempDir)
                .build();

        assertEquals("sample_01.tif", config.buildOutputFilename("sample_01"));
    }

    @Test
    void testBuildOutputFilenameHandlesEmptyName() {
        ExportConfig config = new ExportConfig.Builder()
                .classifierName("test")
                .format(ExportConfig.OutputFormat.PNG)
                .outputDirectory(tempDir)
                .build();

        String result = config.buildOutputFilename("");
        assertNotNull(result);
        assertTrue(result.endsWith(".png"));
        assertFalse(result.startsWith("."));
    }

    @Test
    void testDefaults() {
        ExportConfig config = new ExportConfig.Builder()
                .classifierName("test")
                .outputDirectory(tempDir)
                .build();

        assertEquals(0.5, config.getOverlayOpacity(), 0.001);
        assertEquals(4.0, config.getDownsample(), 0.001);
        assertEquals(ExportConfig.OutputFormat.PNG, config.getFormat());
        assertFalse(config.isIncludeAnnotations());
        assertTrue(config.isAddToWorkflow());
    }

    @Test
    void testOutputFormatExtension() {
        assertEquals("png", ExportConfig.OutputFormat.PNG.getExtension());
        assertEquals("tif", ExportConfig.OutputFormat.TIFF.getExtension());
    }

    @Test
    void testDefaultExportModeIsClassifier() {
        ExportConfig config = new ExportConfig.Builder()
                .classifierName("test")
                .outputDirectory(tempDir)
                .build();

        assertEquals(ExportConfig.ExportMode.CLASSIFIER_OVERLAY, config.getExportMode());
    }

    @Test
    void testIncludeDetectionsDefault() {
        ExportConfig config = new ExportConfig.Builder()
                .classifierName("test")
                .outputDirectory(tempDir)
                .build();

        assertTrue(config.isIncludeDetections());
    }

    @Test
    void testObjectOverlayModeDoesNotRequireClassifier() {
        ExportConfig config = new ExportConfig.Builder()
                .exportMode(ExportConfig.ExportMode.OBJECT_OVERLAY)
                .includeAnnotations(true)
                .outputDirectory(tempDir)
                .build();

        assertEquals(ExportConfig.ExportMode.OBJECT_OVERLAY, config.getExportMode());
        assertNull(config.getClassifierName());
        assertTrue(config.isIncludeAnnotations());
    }

    @Test
    void testObjectOverlayModeRequiresAtLeastOneObjectType() {
        assertThrows(IllegalArgumentException.class, () ->
                new ExportConfig.Builder()
                        .exportMode(ExportConfig.ExportMode.OBJECT_OVERLAY)
                        .includeAnnotations(false)
                        .includeDetections(false)
                        .outputDirectory(tempDir)
                        .build());
    }

    @Test
    void testClassifierModeStillRequiresClassifierName() {
        assertThrows(IllegalArgumentException.class, () ->
                new ExportConfig.Builder()
                        .exportMode(ExportConfig.ExportMode.CLASSIFIER_OVERLAY)
                        .outputDirectory(tempDir)
                        .build());
    }

    @Test
    void testObjectOverlayModeWithDetectionsOnly() {
        ExportConfig config = new ExportConfig.Builder()
                .exportMode(ExportConfig.ExportMode.OBJECT_OVERLAY)
                .includeAnnotations(false)
                .includeDetections(true)
                .outputDirectory(tempDir)
                .build();

        assertFalse(config.isIncludeAnnotations());
        assertTrue(config.isIncludeDetections());
    }

    @Test
    void testObjectOverlayModeWithAnnotationsOnly() {
        ExportConfig config = new ExportConfig.Builder()
                .exportMode(ExportConfig.ExportMode.OBJECT_OVERLAY)
                .includeAnnotations(true)
                .includeDetections(false)
                .outputDirectory(tempDir)
                .build();

        assertTrue(config.isIncludeAnnotations());
        assertFalse(config.isIncludeDetections());
    }
}
