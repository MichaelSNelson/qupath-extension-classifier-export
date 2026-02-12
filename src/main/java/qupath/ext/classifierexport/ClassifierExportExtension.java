package qupath.ext.classifierexport;

import java.util.ResourceBundle;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.scene.control.MenuItem;

import qupath.ext.classifierexport.ui.ExportDialog;
import qupath.lib.common.Version;
import qupath.lib.gui.QuPathGUI;
import qupath.lib.gui.extensions.GitHubProject;
import qupath.lib.gui.extensions.QuPathExtension;

/**
 * QuPath extension for batch exporting project images with pixel classifier
 * overlays rendered on top.
 * <p>
 * Provides a dialog to select a pixel classifier, configure overlay opacity
 * and downsample, choose output format (PNG/TIFF), and export all or selected
 * project images. Optionally adds a reproducible Groovy script to each
 * image's Workflow tab.
 *
 * @author Michael Nelson
 */
public class ClassifierExportExtension implements QuPathExtension, GitHubProject {

    private static final Logger logger = LoggerFactory.getLogger(ClassifierExportExtension.class);

    private static final ResourceBundle resources =
            ResourceBundle.getBundle("qupath.ext.classifierexport.ui.strings");

    private static final String EXTENSION_NAME = resources.getString("name");
    private static final String EXTENSION_DESCRIPTION = resources.getString("description");
    private static final Version EXTENSION_QUPATH_VERSION = Version.parse("v0.6.0");
    private static final GitHubRepo EXTENSION_REPOSITORY =
            GitHubRepo.create(EXTENSION_NAME, "MichaelSNelson", "qupath-extension-classifier-export");

    @Override
    public String getName() {
        return EXTENSION_NAME;
    }

    @Override
    public String getDescription() {
        return EXTENSION_DESCRIPTION;
    }

    @Override
    public Version getQuPathVersion() {
        return EXTENSION_QUPATH_VERSION;
    }

    @Override
    public GitHubRepo getRepository() {
        return EXTENSION_REPOSITORY;
    }

    @Override
    public void installExtension(QuPathGUI qupath) {
        logger.info("Installing extension: {}", EXTENSION_NAME);
        Platform.runLater(() -> addMenuItems(qupath));
    }

    private void addMenuItems(QuPathGUI qupath) {
        var extensionMenu = qupath.getMenu("Extensions>" + EXTENSION_NAME, true);

        MenuItem exportItem = new MenuItem(resources.getString("menu.export"));
        // Require a project with at least one image entry
        exportItem.disableProperty().bind(
                Bindings.createBooleanBinding(
                        () -> qupath.getProject() == null ||
                              qupath.getProject().getImageList().isEmpty(),
                        qupath.projectProperty()
                )
        );
        exportItem.setOnAction(e -> ExportDialog.showDialog(qupath));

        extensionMenu.getItems().add(exportItem);
        logger.info("Menu items added for extension: {}", EXTENSION_NAME);
    }
}
