package qupath.ext.classifierexport.scripting;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import qupath.ext.classifierexport.export.ExportConfig;

class ExportScriptGeneratorTest {

    @TempDir
    File tempDir;

    private ExportConfig config;

    @BeforeEach
    void setUp() {
        config = new ExportConfig.Builder()
                .classifierName("tissue_classifier")
                .overlayOpacity(0.6)
                .downsample(4.0)
                .format(ExportConfig.OutputFormat.PNG)
                .outputDirectory(tempDir)
                .includeAnnotations(true)
                .addToWorkflow(true)
                .build();
    }

    @Test
    void testScriptContainsImports() {
        String script = ExportScriptGenerator.generate(config);

        assertTrue(script.contains("import qupath.lib.classifiers.pixel.PixelClassificationImageServer"));
        assertTrue(script.contains("import qupath.lib.images.writers.ImageWriterTools"));
        assertTrue(script.contains("import qupath.lib.gui.viewer.overlays.HierarchyOverlay"));
        assertTrue(script.contains("import java.awt.AlphaComposite"));
        assertTrue(script.contains("import java.awt.RenderingHints"));
        assertTrue(script.contains("import qupath.lib.regions.RegionRequest"));
    }

    @Test
    void testScriptContainsConfigValues() {
        String script = ExportScriptGenerator.generate(config);

        assertTrue(script.contains("\"tissue_classifier\""));
        assertTrue(script.contains("0.6"));
        assertTrue(script.contains("4.0"));
        assertTrue(script.contains("\"png\""));
        assertTrue(script.contains("includeAnnotations = true"));
    }

    @Test
    void testScriptContainsOutputDirectory() {
        String script = ExportScriptGenerator.generate(config);
        // The output directory path should appear in the script (escaped)
        assertTrue(script.contains("outputDir"));
    }

    @Test
    void testScriptContainsDirectCompositing() {
        String script = ExportScriptGenerator.generate(config);

        assertTrue(script.contains("readRegion"));
        assertTrue(script.contains("AlphaComposite.SRC_OVER"));
        assertTrue(script.contains("createGraphics"));
        assertTrue(script.contains("TYPE_INT_RGB"));
    }

    @Test
    void testScriptContainsMainLoop() {
        String script = ExportScriptGenerator.generate(config);

        assertTrue(script.contains("for (int i = 0; i < entries.size(); i++)"));
        assertTrue(script.contains("entry.readImageData()"));
        assertTrue(script.contains("ImageWriterTools.writeImage"));
    }

    @Test
    void testScriptContainsErrorHandling() {
        String script = ExportScriptGenerator.generate(config);

        assertTrue(script.contains("try {"));
        assertTrue(script.contains("catch (Exception e)"));
        assertTrue(script.contains("FAIL:"));
        assertTrue(script.contains("SKIP:"));
    }

    @Test
    void testScriptContainsCleanup() {
        String script = ExportScriptGenerator.generate(config);

        assertTrue(script.contains("classServer.close()"));
        assertTrue(script.contains("baseServer.close()"));
    }

    @Test
    void testScriptIsAsciiOnly() {
        String script = ExportScriptGenerator.generate(config);
        for (int i = 0; i < script.length(); i++) {
            char c = script.charAt(i);
            assertTrue(c < 128,
                    "Non-ASCII character found at index " + i + ": U+" +
                    String.format("%04X", (int) c) + " '" + c + "'");
        }
    }

    @Test
    void testScriptWithWindowsPath() {
        // Simulate a Windows path with backslashes
        File windowsDir = new File("C:\\Users\\test\\output");
        ExportConfig windowsConfig = new ExportConfig.Builder()
                .classifierName("test")
                .outputDirectory(windowsDir)
                .build();

        String script = ExportScriptGenerator.generate(windowsConfig);

        // Backslashes should be escaped in the output
        assertFalse(script.contains("C:\\U"), "Unescaped backslash found");
        assertTrue(script.contains("C:\\\\"), "Backslashes should be escaped");
    }

    @Test
    void testQuoteMethod() {
        assertEquals("null", ExportScriptGenerator.quote(null));
        assertEquals("\"hello\"", ExportScriptGenerator.quote("hello"));
        assertEquals("\"say \\\"hi\\\"\"", ExportScriptGenerator.quote("say \"hi\""));
        assertEquals("\"C:\\\\path\\\\to\"", ExportScriptGenerator.quote("C:\\path\\to"));
    }

    @Test
    void testScriptWithAnnotationsDisabled() {
        ExportConfig noAnnotations = new ExportConfig.Builder()
                .classifierName("test")
                .outputDirectory(tempDir)
                .includeAnnotations(false)
                .build();

        String script = ExportScriptGenerator.generate(noAnnotations);
        assertTrue(script.contains("includeAnnotations = false"));
    }

    @Test
    void testScriptContainsSummary() {
        String script = ExportScriptGenerator.generate(config);
        assertTrue(script.contains("Export complete:"));
        assertTrue(script.contains("succeeded"));
        assertTrue(script.contains("failed"));
    }

    // --- Object overlay mode tests ---

    @Test
    void testObjectOverlayScriptExcludesClassifier() {
        ExportConfig objConfig = new ExportConfig.Builder()
                .exportMode(ExportConfig.ExportMode.OBJECT_OVERLAY)
                .includeAnnotations(true)
                .includeDetections(true)
                .overlayOpacity(0.7)
                .downsample(4.0)
                .format(ExportConfig.OutputFormat.PNG)
                .outputDirectory(tempDir)
                .build();

        String script = ExportScriptGenerator.generate(objConfig);

        assertFalse(script.contains("PixelClassificationImageServer"),
                "Object overlay script should not reference PixelClassificationImageServer");
        assertFalse(script.contains("classifierName"),
                "Object overlay script should not reference classifierName");
        assertFalse(script.contains("classServer"),
                "Object overlay script should not reference classServer");
    }

    @Test
    void testObjectOverlayScriptContainsOverlayOptions() {
        ExportConfig objConfig = new ExportConfig.Builder()
                .exportMode(ExportConfig.ExportMode.OBJECT_OVERLAY)
                .includeAnnotations(true)
                .includeDetections(true)
                .outputDirectory(tempDir)
                .build();

        String script = ExportScriptGenerator.generate(objConfig);

        assertTrue(script.contains("OverlayOptions"));
        assertTrue(script.contains("HierarchyOverlay"));
        assertTrue(script.contains("setShowAnnotations"));
        assertTrue(script.contains("setShowDetections"));
    }

    @Test
    void testObjectOverlayScriptDetectionsOnly() {
        ExportConfig objConfig = new ExportConfig.Builder()
                .exportMode(ExportConfig.ExportMode.OBJECT_OVERLAY)
                .includeAnnotations(false)
                .includeDetections(true)
                .outputDirectory(tempDir)
                .build();

        String script = ExportScriptGenerator.generate(objConfig);

        assertTrue(script.contains("includeAnnotations = false"));
        assertTrue(script.contains("includeDetections = true"));
    }

    @Test
    void testObjectOverlayScriptAnnotationsOnly() {
        ExportConfig objConfig = new ExportConfig.Builder()
                .exportMode(ExportConfig.ExportMode.OBJECT_OVERLAY)
                .includeAnnotations(true)
                .includeDetections(false)
                .outputDirectory(tempDir)
                .build();

        String script = ExportScriptGenerator.generate(objConfig);

        assertTrue(script.contains("includeAnnotations = true"));
        assertTrue(script.contains("includeDetections = false"));
    }

    @Test
    void testObjectOverlayScriptIsAsciiOnly() {
        ExportConfig objConfig = new ExportConfig.Builder()
                .exportMode(ExportConfig.ExportMode.OBJECT_OVERLAY)
                .includeAnnotations(true)
                .includeDetections(true)
                .outputDirectory(tempDir)
                .build();

        String script = ExportScriptGenerator.generate(objConfig);
        for (int i = 0; i < script.length(); i++) {
            char c = script.charAt(i);
            assertTrue(c < 128,
                    "Non-ASCII character found at index " + i + ": U+" +
                    String.format("%04X", (int) c) + " '" + c + "'");
        }
    }

    @Test
    void testObjectOverlayScriptContainsSummary() {
        ExportConfig objConfig = new ExportConfig.Builder()
                .exportMode(ExportConfig.ExportMode.OBJECT_OVERLAY)
                .includeAnnotations(true)
                .outputDirectory(tempDir)
                .build();

        String script = ExportScriptGenerator.generate(objConfig);
        assertTrue(script.contains("Export complete:"));
        assertTrue(script.contains("succeeded"));
        assertTrue(script.contains("failed"));
    }

    @Test
    void testClassifierModeScriptUnchanged() {
        // Verify that classifier mode still produces the same script structure
        String script = ExportScriptGenerator.generate(config);
        assertTrue(script.contains("PixelClassificationImageServer"));
        assertTrue(script.contains("classifierName"));
        assertTrue(script.contains("Classifier Overlay Export Script"));
    }
}
