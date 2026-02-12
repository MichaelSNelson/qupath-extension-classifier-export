package qupath.ext.classifierexport.export;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import qupath.lib.classifiers.pixel.PixelClassificationImageServer;
import qupath.lib.classifiers.pixel.PixelClassifier;
import qupath.lib.gui.viewer.OverlayOptions;
import qupath.lib.gui.viewer.overlays.HierarchyOverlay;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.ImageServer;
import qupath.lib.images.writers.ImageWriterTools;
import qupath.lib.regions.RegionRequest;

/**
 * Exports a single image with a pixel classifier overlay rendered on top.
 * <p>
 * Uses direct compositing for performance: reads the base image and
 * classification result each as a single downsampled BufferedImage,
 * composites with Java2D AlphaComposite, and writes to disk.
 * This avoids the tile-by-tile overhead of RenderedImageServer.
 */
public class ImageExporter {

    private static final Logger logger = LoggerFactory.getLogger(ImageExporter.class);

    private ImageExporter() {
        // Utility class
    }

    /**
     * Exports a single image entry with the pixel classifier overlay rendered on top.
     * <p>
     * Uses direct compositing rather than RenderedImageServer for significantly
     * better performance on batch exports.
     *
     * @param imageData  the image data to export (caller is responsible for closing)
     * @param classifier the pixel classifier to apply as overlay
     * @param config     export configuration (opacity, downsample, format, output dir)
     * @param entryName  the image entry name (used for filename generation)
     * @throws IOException if the export fails
     * @throws IllegalArgumentException if the classifier does not support this image
     */
    public static void exportImage(ImageData<BufferedImage> imageData,
                                   PixelClassifier classifier,
                                   ExportConfig config,
                                   String entryName) throws IOException {

        if (!classifier.supportsImage(imageData)) {
            throw new IllegalArgumentException(
                    "Classifier does not support image: " + entryName);
        }

        ImageServer<BufferedImage> baseServer = imageData.getServer();
        PixelClassificationImageServer classificationServer = null;

        try {
            classificationServer = new PixelClassificationImageServer(imageData, classifier);

            double downsample = config.getDownsample();

            // Compute output dimensions at target downsample
            int outputWidth = (int) Math.ceil(baseServer.getWidth() / downsample);
            int outputHeight = (int) Math.ceil(baseServer.getHeight() / downsample);

            // Create region request for the full image at target downsample
            RegionRequest request = RegionRequest.createInstance(
                    baseServer.getPath(),
                    downsample,
                    0, 0,
                    baseServer.getWidth(),
                    baseServer.getHeight());

            // Read base image in one call (server handles internal tiling)
            logger.debug("Reading base image at downsample {} for: {}", downsample, entryName);
            BufferedImage baseImage = baseServer.readRegion(request);

            // Read classification in one call (server handles internal tiling)
            logger.debug("Reading classification at downsample {} for: {}", downsample, entryName);
            RegionRequest classRequest = RegionRequest.createInstance(
                    classificationServer.getPath(),
                    downsample,
                    0, 0,
                    classificationServer.getWidth(),
                    classificationServer.getHeight());
            BufferedImage classImage = classificationServer.readRegion(classRequest);

            // Create output image and composite
            BufferedImage result = new BufferedImage(
                    baseImage.getWidth(),
                    baseImage.getHeight(),
                    BufferedImage.TYPE_INT_RGB);

            Graphics2D g2d = result.createGraphics();
            g2d.setRenderingHint(
                    RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);

            // Draw the base image
            g2d.drawImage(baseImage, 0, 0, null);

            // Composite classification overlay with specified opacity
            float opacity = (float) config.getOverlayOpacity();
            if (opacity > 0 && classImage != null) {
                g2d.setComposite(AlphaComposite.getInstance(
                        AlphaComposite.SRC_OVER, opacity));
                g2d.drawImage(classImage,
                        0, 0,
                        baseImage.getWidth(), baseImage.getHeight(),
                        null);
            }

            // Optional: paint annotations/detections on top
            if (config.isIncludeAnnotations()) {
                // Reset composite for annotation drawing
                g2d.setComposite(AlphaComposite.getInstance(
                        AlphaComposite.SRC_OVER, 1.0f));
                paintObjects(g2d, imageData, downsample, outputWidth, outputHeight, true, true);
            }

            g2d.dispose();

            // Free intermediate images
            baseImage = null;
            classImage = null;

            // Write to disk
            String filename = config.buildOutputFilename(entryName);
            File outputFile = new File(config.getOutputDirectory(), filename);
            ImageWriterTools.writeImage(result, outputFile.getAbsolutePath());

            logger.info("Exported: {}", outputFile.getAbsolutePath());

        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("Failed to export image: " + entryName, e);
        } finally {
            if (classificationServer != null) {
                try {
                    classificationServer.close();
                } catch (Exception e) {
                    logger.warn("Error closing classification server for: {}", entryName, e);
                }
            }
        }
    }

    /**
     * Exports a single image entry with object overlays (annotations and/or detections)
     * rendered on top, without requiring a pixel classifier.
     *
     * @param imageData  the image data to export (caller is responsible for closing)
     * @param config     export configuration (opacity, downsample, format, output dir, object types)
     * @param entryName  the image entry name (used for filename generation)
     * @throws IOException if the export fails
     */
    public static void exportObjectOverlay(ImageData<BufferedImage> imageData,
                                           ExportConfig config,
                                           String entryName) throws IOException {

        ImageServer<BufferedImage> baseServer = imageData.getServer();

        try {
            double downsample = config.getDownsample();

            int outputWidth = (int) Math.ceil(baseServer.getWidth() / downsample);
            int outputHeight = (int) Math.ceil(baseServer.getHeight() / downsample);

            RegionRequest request = RegionRequest.createInstance(
                    baseServer.getPath(),
                    downsample,
                    0, 0,
                    baseServer.getWidth(),
                    baseServer.getHeight());

            logger.debug("Reading base image at downsample {} for: {}", downsample, entryName);
            BufferedImage baseImage = baseServer.readRegion(request);

            // Create output image and draw the base
            BufferedImage result = new BufferedImage(
                    baseImage.getWidth(),
                    baseImage.getHeight(),
                    BufferedImage.TYPE_INT_RGB);

            Graphics2D g2d = result.createGraphics();
            g2d.setRenderingHint(
                    RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);

            g2d.drawImage(baseImage, 0, 0, null);

            // Paint object overlays with configured opacity
            float opacity = (float) config.getOverlayOpacity();
            if (opacity > 0) {
                g2d.setComposite(AlphaComposite.getInstance(
                        AlphaComposite.SRC_OVER, opacity));
                paintObjects(g2d, imageData, downsample, outputWidth, outputHeight,
                        config.isIncludeAnnotations(), config.isIncludeDetections());
            }

            g2d.dispose();
            baseImage = null;

            String filename = config.buildOutputFilename(entryName);
            File outputFile = new File(config.getOutputDirectory(), filename);
            ImageWriterTools.writeImage(result, outputFile.getAbsolutePath());

            logger.info("Exported: {}", outputFile.getAbsolutePath());

        } catch (Exception e) {
            throw new IOException("Failed to export image: " + entryName, e);
        }
    }

    /**
     * Paint object overlays (annotations and/or detections) directly onto a graphics context.
     *
     * @param g2d             the graphics context to paint on
     * @param imageData       the image data containing the object hierarchy
     * @param downsample      the current downsample factor
     * @param width           the output width in pixels
     * @param height          the output height in pixels
     * @param showAnnotations whether to include annotations in the overlay
     * @param showDetections  whether to include detections in the overlay
     */
    private static void paintObjects(Graphics2D g2d,
                                     ImageData<BufferedImage> imageData,
                                     double downsample,
                                     int width, int height,
                                     boolean showAnnotations,
                                     boolean showDetections) {
        try {
            var overlayOptions = new OverlayOptions();
            overlayOptions.setShowAnnotations(showAnnotations);
            overlayOptions.setShowDetections(showDetections);
            var hierarchyOverlay = new HierarchyOverlay(null, overlayOptions, imageData);

            // Scale the graphics context to image coordinates
            var gCopy = (Graphics2D) g2d.create();
            gCopy.scale(1.0 / downsample, 1.0 / downsample);

            var region = qupath.lib.regions.ImageRegion.createInstance(
                    0, 0,
                    imageData.getServer().getWidth(),
                    imageData.getServer().getHeight(),
                    0, 0);

            hierarchyOverlay.paintOverlay(gCopy, region, downsample, imageData, true);
            gCopy.dispose();
        } catch (Exception e) {
            logger.warn("Failed to paint objects: {}", e.getMessage());
        }
    }
}
