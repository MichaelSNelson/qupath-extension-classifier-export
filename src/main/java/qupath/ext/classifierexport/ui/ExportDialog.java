package qupath.ext.classifierexport.ui;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Separator;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.CheckBoxListCell;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.util.StringConverter;

import qupath.ext.classifierexport.export.ClassifierExportTask;
import qupath.ext.classifierexport.export.ExportConfig;
import qupath.ext.classifierexport.export.ExportConfig.ExportMode;
import qupath.ext.classifierexport.export.ExportConfig.OutputFormat;
import qupath.ext.classifierexport.export.ExportResult;
import qupath.ext.classifierexport.preferences.ExportPreferences;
import qupath.ext.classifierexport.scripting.ExportScriptGenerator;
import qupath.fx.dialogs.Dialogs;
import qupath.lib.classifiers.pixel.PixelClassifier;
import qupath.lib.gui.QuPathGUI;
import qupath.lib.projects.ProjectImageEntry;

/**
 * Main dialog for configuring and running the classifier overlay export.
 * <p>
 * All settings are persisted across sessions via {@link ExportPreferences}.
 */
public class ExportDialog {

    private static final Logger logger = LoggerFactory.getLogger(ExportDialog.class);
    private static final ResourceBundle resources =
            ResourceBundle.getBundle("qupath.ext.classifierexport.ui.strings");

    private final QuPathGUI qupath;
    private final Stage stage;

    // Controls
    private ComboBox<ExportMode> modeCombo;
    private ComboBox<String> classifierCombo;
    private Slider opacitySlider;
    private Label opacityValueLabel;
    private ComboBox<Double> downsampleCombo;
    private ComboBox<OutputFormat> formatCombo;
    private TextField outputDirField;
    private CheckBox includeAnnotationsCheck;
    private CheckBox includeDetectionsCheck;
    private CheckBox includeAnnotationsObjCheck;
    private CheckBox addToWorkflowCheck;
    private ListView<ImageEntryItem> imageListView;
    private ProgressBar progressBar;
    private Label statusLabel;
    private Button exportButton;
    private Button cancelButton;

    // Nodes that need visibility toggling between modes
    private Label headerLabel;
    private Label classifierLabel;
    private HBox classifierBox;

    private ClassifierExportTask currentTask;

    private ExportDialog(QuPathGUI qupath) {
        this.qupath = qupath;
        this.stage = new Stage();
        stage.initModality(Modality.WINDOW_MODAL);
        stage.initOwner(qupath.getStage());
        stage.setTitle(resources.getString("dialog.title"));
        stage.setMinWidth(550);
        stage.setMinHeight(600);
        buildUI();
        populateClassifiers();
        populateImageList();
        restorePreferences();
    }

    /**
     * Show the export dialog.
     *
     * @param qupath the QuPath GUI instance
     */
    public static void showDialog(QuPathGUI qupath) {
        var dialog = new ExportDialog(qupath);
        dialog.stage.show();
    }

    private void buildUI() {
        var root = new VBox(10);
        root.setPadding(new Insets(15));

        // Header
        headerLabel = new Label(resources.getString("dialog.header.classifier"));
        headerLabel.setWrapText(true);

        // Settings grid
        var grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);

        int row = 0;

        // Export mode selection (first row)
        grid.add(new Label(resources.getString("label.exportMode")), 0, row);
        modeCombo = new ComboBox<>(FXCollections.observableArrayList(ExportMode.values()));
        modeCombo.setValue(ExportMode.CLASSIFIER_OVERLAY);
        modeCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(ExportMode mode) {
                if (mode == null) return "";
                return mode == ExportMode.CLASSIFIER_OVERLAY
                        ? resources.getString("mode.classifierOverlay")
                        : resources.getString("mode.objectOverlay");
            }

            @Override
            public ExportMode fromString(String string) {
                return ExportMode.CLASSIFIER_OVERLAY;
            }
        });
        grid.add(modeCombo, 1, row);
        row++;

        // Classifier selection
        classifierLabel = new Label(resources.getString("label.classifier"));
        grid.add(classifierLabel, 0, row);
        classifierCombo = new ComboBox<>();
        classifierCombo.setMaxWidth(Double.MAX_VALUE);
        GridPane.setHgrow(classifierCombo, Priority.ALWAYS);
        var refreshButton = new Button(resources.getString("button.refresh"));
        refreshButton.setOnAction(e -> populateClassifiers());
        classifierBox = new HBox(5, classifierCombo, refreshButton);
        HBox.setHgrow(classifierCombo, Priority.ALWAYS);
        grid.add(classifierBox, 1, row);
        row++;

        // Opacity slider
        grid.add(new Label(resources.getString("label.opacity")), 0, row);
        opacitySlider = new Slider(0.0, 1.0, 0.5);
        opacitySlider.setShowTickMarks(true);
        opacitySlider.setShowTickLabels(true);
        opacitySlider.setMajorTickUnit(0.25);
        opacitySlider.setBlockIncrement(0.05);
        opacityValueLabel = new Label("0.50");
        opacityValueLabel.setMinWidth(35);
        opacitySlider.valueProperty().addListener((obs, oldVal, newVal) ->
                opacityValueLabel.setText(String.format("%.2f", newVal.doubleValue())));
        var opacityBox = new HBox(5, opacitySlider, opacityValueLabel);
        HBox.setHgrow(opacitySlider, Priority.ALWAYS);
        grid.add(opacityBox, 1, row);
        row++;

        // Downsample combo
        grid.add(new Label(resources.getString("label.downsample")), 0, row);
        downsampleCombo = new ComboBox<>(FXCollections.observableArrayList(
                1.0, 2.0, 4.0, 8.0, 16.0, 32.0));
        downsampleCombo.setEditable(true);
        downsampleCombo.setValue(4.0);
        downsampleCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Double value) {
                if (value == null) return "";
                return value == Math.floor(value) ?
                        String.valueOf(value.intValue()) :
                        String.valueOf(value);
            }

            @Override
            public Double fromString(String string) {
                try {
                    return Double.parseDouble(string);
                } catch (NumberFormatException e) {
                    return 4.0;
                }
            }
        });
        grid.add(downsampleCombo, 1, row);
        row++;

        // Format combo
        grid.add(new Label(resources.getString("label.format")), 0, row);
        formatCombo = new ComboBox<>(FXCollections.observableArrayList(OutputFormat.values()));
        formatCombo.setValue(OutputFormat.PNG);
        grid.add(formatCombo, 1, row);
        row++;

        // Output directory
        grid.add(new Label(resources.getString("label.outputDir")), 0, row);
        outputDirField = new TextField();
        outputDirField.setPromptText("Select output folder...");
        HBox.setHgrow(outputDirField, Priority.ALWAYS);
        var browseButton = new Button(resources.getString("button.browse"));
        browseButton.setOnAction(e -> browseOutputDirectory());
        var dirBox = new HBox(5, outputDirField, browseButton);
        HBox.setHgrow(outputDirField, Priority.ALWAYS);
        grid.add(dirBox, 1, row);
        row++;

        // Classifier mode checkbox: include annotations/detections on top of classifier
        includeAnnotationsCheck = new CheckBox(resources.getString("label.includeAnnotations"));
        grid.add(includeAnnotationsCheck, 1, row);
        row++;

        // Object overlay mode checkboxes
        includeAnnotationsObjCheck = new CheckBox(resources.getString("label.includeAnnotationsObj"));
        includeAnnotationsObjCheck.setSelected(true);
        grid.add(includeAnnotationsObjCheck, 1, row);
        row++;

        includeDetectionsCheck = new CheckBox(resources.getString("label.includeDetections"));
        includeDetectionsCheck.setSelected(true);
        grid.add(includeDetectionsCheck, 1, row);
        row++;

        addToWorkflowCheck = new CheckBox(resources.getString("label.addToWorkflow"));
        addToWorkflowCheck.setSelected(true);
        grid.add(addToWorkflowCheck, 1, row);
        row++;

        // Set up mode switching listener
        modeCombo.valueProperty().addListener((obs, oldMode, newMode) -> updateModeVisibility(newMode));
        // Initialize visibility for default mode
        updateModeVisibility(ExportMode.CLASSIFIER_OVERLAY);

        // Image selection
        var imagesLabel = new Label(resources.getString("label.imagesToExport"));

        var selectAllButton = new Button(resources.getString("button.selectAll"));
        selectAllButton.setOnAction(e -> setAllImagesSelected(true));
        var deselectAllButton = new Button(resources.getString("button.deselectAll"));
        deselectAllButton.setOnAction(e -> setAllImagesSelected(false));
        var selectionButtons = new HBox(5, selectAllButton, deselectAllButton);

        var imagesHeader = new HBox(10, imagesLabel, selectionButtons);
        imagesHeader.setAlignment(Pos.CENTER_LEFT);

        imageListView = new ListView<>();
        imageListView.setPrefHeight(200);
        imageListView.setCellFactory(lv ->
                new CheckBoxListCell<>(ImageEntryItem::selectedProperty));
        VBox.setVgrow(imageListView, Priority.ALWAYS);

        // Progress area
        progressBar = new ProgressBar(0);
        progressBar.setMaxWidth(Double.MAX_VALUE);
        progressBar.setVisible(false);

        statusLabel = new Label();
        statusLabel.setMaxWidth(Double.MAX_VALUE);

        // Buttons
        exportButton = new Button(resources.getString("button.export"));
        exportButton.setDefaultButton(true);
        exportButton.setOnAction(e -> startExport());

        cancelButton = new Button(resources.getString("button.cancel"));
        cancelButton.setDisable(true);
        cancelButton.setOnAction(e -> cancelExport());

        var closeButton = new Button(resources.getString("button.close"));
        closeButton.setCancelButton(true);
        closeButton.setOnAction(e -> stage.close());

        var buttonBar = new HBox(10, exportButton, cancelButton, closeButton);
        buttonBar.setAlignment(Pos.CENTER_RIGHT);

        // Assemble
        root.getChildren().addAll(
                headerLabel,
                grid,
                new Separator(),
                imagesHeader,
                imageListView,
                new Separator(),
                progressBar,
                statusLabel,
                buttonBar
        );

        var scene = new Scene(root, 580, 700);
        stage.setScene(scene);
    }

    /**
     * Toggle visibility of controls based on the selected export mode.
     */
    private void updateModeVisibility(ExportMode mode) {
        boolean isClassifier = (mode == ExportMode.CLASSIFIER_OVERLAY);

        // Classifier-specific controls
        classifierLabel.setVisible(isClassifier);
        classifierLabel.setManaged(isClassifier);
        classifierBox.setVisible(isClassifier);
        classifierBox.setManaged(isClassifier);
        includeAnnotationsCheck.setVisible(isClassifier);
        includeAnnotationsCheck.setManaged(isClassifier);

        // Object overlay-specific controls
        includeAnnotationsObjCheck.setVisible(!isClassifier);
        includeAnnotationsObjCheck.setManaged(!isClassifier);
        includeDetectionsCheck.setVisible(!isClassifier);
        includeDetectionsCheck.setManaged(!isClassifier);

        // Update header text
        headerLabel.setText(isClassifier
                ? resources.getString("dialog.header.classifier")
                : resources.getString("dialog.header.object"));
    }

    /**
     * Restore UI controls from persistent preferences.
     */
    private void restorePreferences() {
        // Export mode
        String savedMode = ExportPreferences.getExportMode();
        try {
            modeCombo.setValue(ExportMode.valueOf(savedMode));
        } catch (IllegalArgumentException e) {
            // Keep default
        }

        // Classifier - select saved name if it exists in the dropdown
        String savedClassifier = ExportPreferences.getClassifierName();
        if (savedClassifier != null && !savedClassifier.isEmpty()
                && classifierCombo.getItems().contains(savedClassifier)) {
            classifierCombo.setValue(savedClassifier);
        }

        // Opacity
        opacitySlider.setValue(ExportPreferences.getOverlayOpacity());
        opacityValueLabel.setText(String.format("%.2f", ExportPreferences.getOverlayOpacity()));

        // Downsample
        double savedDs = ExportPreferences.getDownsample();
        if (savedDs >= 1.0) {
            downsampleCombo.setValue(savedDs);
        }

        // Format
        String savedFormat = ExportPreferences.getOutputFormat();
        try {
            formatCombo.setValue(OutputFormat.valueOf(savedFormat));
        } catch (IllegalArgumentException e) {
            // Keep default
        }

        // Output directory
        String savedDir = ExportPreferences.getOutputDirectory();
        if (savedDir != null && !savedDir.isEmpty()) {
            outputDirField.setText(savedDir);
        }

        // Checkboxes
        includeAnnotationsCheck.setSelected(ExportPreferences.isIncludeAnnotations());
        includeDetectionsCheck.setSelected(ExportPreferences.isIncludeDetections());
        addToWorkflowCheck.setSelected(ExportPreferences.isAddToWorkflow());
    }

    /**
     * Save current UI state to persistent preferences.
     */
    private void savePreferences() {
        ExportMode mode = modeCombo.getValue();
        if (mode != null) {
            ExportPreferences.setExportMode(mode.name());
        }
        String classifier = classifierCombo.getValue();
        if (classifier != null) {
            ExportPreferences.setClassifierName(classifier);
        }
        ExportPreferences.setOverlayOpacity(opacitySlider.getValue());
        Double ds = downsampleCombo.getValue();
        if (ds != null) {
            ExportPreferences.setDownsample(ds);
        }
        OutputFormat fmt = formatCombo.getValue();
        if (fmt != null) {
            ExportPreferences.setOutputFormat(fmt.name());
        }
        String dir = outputDirField.getText();
        if (dir != null) {
            ExportPreferences.setOutputDirectory(dir);
        }
        ExportPreferences.setIncludeAnnotations(includeAnnotationsCheck.isSelected());
        ExportPreferences.setIncludeDetections(includeDetectionsCheck.isSelected());
        ExportPreferences.setAddToWorkflow(addToWorkflowCheck.isSelected());
    }

    private void populateClassifiers() {
        classifierCombo.getItems().clear();
        var project = qupath.getProject();
        if (project == null) return;
        try {
            var names = project.getPixelClassifiers().getNames();
            classifierCombo.getItems().addAll(names);
            if (!names.isEmpty()) {
                // Try to restore saved selection, otherwise pick first
                String savedClassifier = ExportPreferences.getClassifierName();
                if (savedClassifier != null && names.contains(savedClassifier)) {
                    classifierCombo.setValue(savedClassifier);
                } else {
                    classifierCombo.getSelectionModel().selectFirst();
                }
            } else {
                statusLabel.setText(resources.getString("message.noClassifiers"));
            }
        } catch (IOException e) {
            logger.error("Failed to load pixel classifier names", e);
            Dialogs.showErrorMessage(
                    resources.getString("error.title"),
                    resources.getString("error.loadClassifiers"));
        }
    }

    private void populateImageList() {
        var project = qupath.getProject();
        if (project == null) return;

        ObservableList<ImageEntryItem> items = FXCollections.observableArrayList();
        for (var entry : project.getImageList()) {
            items.add(new ImageEntryItem(entry, true));
        }
        imageListView.setItems(items);
    }

    private void setAllImagesSelected(boolean selected) {
        for (var item : imageListView.getItems()) {
            item.setSelected(selected);
        }
    }

    private void browseOutputDirectory() {
        var chooser = new DirectoryChooser();
        chooser.setTitle(resources.getString("label.outputDir"));

        // Start from current field value if valid
        String current = outputDirField.getText();
        if (current != null && !current.isEmpty()) {
            File dir = new File(current);
            if (dir.isDirectory()) {
                chooser.setInitialDirectory(dir);
            }
        }

        File selected = chooser.showDialog(stage);
        if (selected != null) {
            outputDirField.setText(selected.getAbsolutePath());
        }
    }

    private void startExport() {
        ExportMode mode = modeCombo.getValue();
        boolean isObjectMode = (mode == ExportMode.OBJECT_OVERLAY);

        // Validate classifier (only in classifier mode)
        String classifierName = null;
        if (!isObjectMode) {
            classifierName = classifierCombo.getValue();
            if (classifierName == null || classifierName.isEmpty()) {
                Dialogs.showWarningNotification(
                        resources.getString("name"),
                        resources.getString("error.noClassifier"));
                return;
            }
        }

        // Validate object type selection (only in object mode)
        if (isObjectMode) {
            if (!includeAnnotationsObjCheck.isSelected() && !includeDetectionsCheck.isSelected()) {
                Dialogs.showWarningNotification(
                        resources.getString("name"),
                        resources.getString("error.noObjectTypes"));
                return;
            }
        }

        // Validate output directory
        String dirPath = outputDirField.getText();
        if (dirPath == null || dirPath.isEmpty()) {
            Dialogs.showWarningNotification(
                    resources.getString("name"),
                    resources.getString("error.invalidDir"));
            return;
        }
        File outputDir = new File(dirPath);
        if (!outputDir.isDirectory()) {
            if (!outputDir.mkdirs()) {
                Dialogs.showWarningNotification(
                        resources.getString("name"),
                        resources.getString("error.invalidDir"));
                return;
            }
        }

        // Validate downsample
        Double downsample = downsampleCombo.getValue();
        if (downsample == null || downsample < 1.0) {
            Dialogs.showWarningNotification(
                    resources.getString("name"),
                    "Downsample must be >= 1.0");
            return;
        }

        // Collect selected entries
        List<ProjectImageEntry<BufferedImage>> selectedEntries = new ArrayList<>();
        for (var item : imageListView.getItems()) {
            if (item.isSelected()) {
                selectedEntries.add(item.getEntry());
            }
        }
        if (selectedEntries.isEmpty()) {
            Dialogs.showWarningNotification(
                    resources.getString("name"),
                    resources.getString("error.noImages"));
            return;
        }

        // Build config
        var configBuilder = new ExportConfig.Builder()
                .exportMode(mode)
                .overlayOpacity(opacitySlider.getValue())
                .downsample(downsample)
                .format(formatCombo.getValue())
                .outputDirectory(outputDir)
                .addToWorkflow(addToWorkflowCheck.isSelected());

        if (isObjectMode) {
            configBuilder
                    .includeAnnotations(includeAnnotationsObjCheck.isSelected())
                    .includeDetections(includeDetectionsCheck.isSelected());
        } else {
            configBuilder
                    .classifierName(classifierName)
                    .includeAnnotations(includeAnnotationsCheck.isSelected());
        }

        ExportConfig config = configBuilder.build();

        // Save preferences for next session
        savePreferences();

        // Load classifier only for classifier mode
        PixelClassifier classifier = null;
        if (!isObjectMode) {
            try {
                classifier = qupath.getProject().getPixelClassifiers().get(classifierName);
            } catch (Exception e) {
                logger.error("Failed to load classifier: {}", classifierName, e);
                Dialogs.showErrorMessage(
                        resources.getString("error.title"),
                        String.format(resources.getString("error.classifierLoad"), classifierName));
                return;
            }
        }

        // Generate workflow script (if needed for Workflow tab)
        String workflowScript = null;
        if (config.isAddToWorkflow()) {
            workflowScript = ExportScriptGenerator.generate(config);
        }

        // Run export in background
        currentTask = new ClassifierExportTask(selectedEntries, classifier, config, workflowScript);

        progressBar.setVisible(true);
        progressBar.progressProperty().bind(currentTask.progressProperty());
        statusLabel.textProperty().bind(currentTask.messageProperty());
        exportButton.setDisable(true);
        cancelButton.setDisable(false);

        currentTask.setOnSucceeded(e -> Platform.runLater(() -> onExportComplete(currentTask.getValue())));
        currentTask.setOnFailed(e -> Platform.runLater(() -> onExportFailed(currentTask.getException())));
        currentTask.setOnCancelled(e -> Platform.runLater(this::onExportCancelled));

        Thread exportThread = new Thread(currentTask, "OverlayExport");
        exportThread.setDaemon(true);
        exportThread.start();
    }

    private void cancelExport() {
        if (currentTask != null && currentTask.isRunning()) {
            currentTask.cancel();
        }
    }

    private void onExportComplete(ExportResult result) {
        unbindProgress();

        statusLabel.setText(result.getSummary());
        if (result.hasErrors()) {
            String errorText = String.join("\n", result.getErrors());
            Dialogs.showErrorMessage(
                    resources.getString("error.title"),
                    result.getSummary() + "\n\nErrors:\n" + errorText);
        } else {
            Dialogs.showInfoNotification(
                    resources.getString("name"),
                    result.getSummary());
        }
    }

    private void onExportFailed(Throwable exception) {
        unbindProgress();
        logger.error("Export task failed", exception);

        String message = exception != null ? exception.getMessage() : "Unknown error";
        statusLabel.setText("Export failed: " + message);
        Dialogs.showErrorMessage(
                resources.getString("error.title"),
                "Export failed: " + message);
    }

    private void onExportCancelled() {
        unbindProgress();
        statusLabel.setText("Export cancelled.");
    }

    private void unbindProgress() {
        progressBar.progressProperty().unbind();
        statusLabel.textProperty().unbind();
        exportButton.setDisable(false);
        cancelButton.setDisable(true);
    }

    /**
     * Wrapper around a {@link ProjectImageEntry} for use in a CheckBoxListCell.
     */
    public static class ImageEntryItem {

        private final ProjectImageEntry<BufferedImage> entry;
        private final BooleanProperty selected;

        public ImageEntryItem(ProjectImageEntry<BufferedImage> entry, boolean selected) {
            this.entry = entry;
            this.selected = new SimpleBooleanProperty(selected);
        }

        public ProjectImageEntry<BufferedImage> getEntry() {
            return entry;
        }

        public boolean isSelected() {
            return selected.get();
        }

        public void setSelected(boolean value) {
            selected.set(value);
        }

        public BooleanProperty selectedProperty() {
            return selected;
        }

        @Override
        public String toString() {
            return entry.getImageName();
        }
    }
}
