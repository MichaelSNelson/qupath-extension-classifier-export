package qupath.ext.classifierexport.export;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javafx.concurrent.Task;
import qupath.lib.classifiers.pixel.PixelClassifier;
import qupath.lib.images.ImageData;
import qupath.lib.plugins.workflow.DefaultScriptableWorkflowStep;
import qupath.lib.projects.ProjectImageEntry;

/**
 * Background JavaFX Task that exports selected project images with a
 * classifier overlay.
 * <p>
 * Reports progress (N of M images) and handles errors per-image,
 * continuing to process remaining images if one fails.
 */
public class ClassifierExportTask extends Task<ExportResult> {

    private static final Logger logger = LoggerFactory.getLogger(ClassifierExportTask.class);

    private final List<ProjectImageEntry<BufferedImage>> entries;
    private final PixelClassifier classifier;
    private final ExportConfig config;
    private final String workflowScript;

    /**
     * Create a new export task.
     *
     * @param entries    the project image entries to export
     * @param classifier the pixel classifier to apply (null for object overlay mode)
     * @param config     the export configuration
     * @param workflowScript the Groovy script to add to the Workflow tab (null to skip)
     */
    public ClassifierExportTask(List<ProjectImageEntry<BufferedImage>> entries,
                                PixelClassifier classifier,
                                ExportConfig config,
                                String workflowScript) {
        this.entries = List.copyOf(entries);
        this.classifier = classifier;
        this.config = config;
        this.workflowScript = workflowScript;
    }

    @Override
    protected ExportResult call() throws Exception {
        int total = entries.size();
        int succeeded = 0;
        int failed = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();

        for (int i = 0; i < total; i++) {
            if (isCancelled()) {
                logger.info("Export cancelled by user after {} of {} images", i, total);
                break;
            }

            var entry = entries.get(i);
            String entryName = entry.getImageName();

            updateMessage(String.format("Exporting %d of %d: %s", i + 1, total, entryName));
            updateProgress(i, total);

            ImageData<BufferedImage> imageData = null;
            try {
                imageData = entry.readImageData();

                if (config.getExportMode() == ExportConfig.ExportMode.OBJECT_OVERLAY) {
                    ImageExporter.exportObjectOverlay(imageData, config, entryName);
                } else {
                    // Classifier overlay mode - check compatibility first
                    if (!classifier.supportsImage(imageData)) {
                        skipped++;
                        String msg = entryName + ": classifier does not support this image";
                        errors.add(msg);
                        logger.warn("Skipping {}: classifier does not support this image", entryName);
                        continue;
                    }
                    ImageExporter.exportImage(imageData, classifier, config, entryName);
                }
                succeeded++;

                // Add workflow step if configured
                if (config.isAddToWorkflow() && workflowScript != null) {
                    addWorkflowStep(imageData, entry);
                }

            } catch (Exception e) {
                failed++;
                String errorMsg = entryName + ": " + e.getMessage();
                errors.add(errorMsg);
                logger.error("Failed to export image: {}", entryName, e);
            } finally {
                // Release image data to free memory
                if (imageData != null) {
                    try {
                        imageData.getServer().close();
                    } catch (Exception e) {
                        logger.warn("Error closing image server for: {}", entryName, e);
                    }
                }
            }
        }

        updateProgress(total, total);
        updateMessage("Export complete");

        return new ExportResult(succeeded, failed, skipped, errors);
    }

    /**
     * Add the export script as a workflow step to the image's history.
     */
    private void addWorkflowStep(ImageData<BufferedImage> imageData,
                                 ProjectImageEntry<BufferedImage> entry) {
        try {
            String stepName = config.getExportMode() == ExportConfig.ExportMode.OBJECT_OVERLAY
                    ? "Object Overlay Export"
                    : "Classifier Export";
            imageData.getHistoryWorkflow().addStep(
                    new DefaultScriptableWorkflowStep(
                            stepName,
                            workflowScript
                    )
            );
            // Save the ImageData so the workflow step persists
            entry.saveImageData(imageData);
            logger.debug("Added workflow step for: {}", entry.getImageName());
        } catch (Exception e) {
            logger.warn("Failed to add workflow step for: {}", entry.getImageName(), e);
        }
    }
}
