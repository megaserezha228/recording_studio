package com.studio.ui;

import com.studio.model.Client;
import com.studio.model.ClientRole;
import com.studio.service.ClientService;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.*;
import javafx.stage.Window;
import java.io.IOException;
import java.util.Optional;

public final class ClientDialog {
    @FXML private TextField fullName;
    @FXML private TextField email;
    @FXML private TextField phone;
    @FXML private ComboBox<ClientRole> role;

    public static Optional<Client> show(Window owner, ClientService service, Client original) {
        ClientDialog form = new ClientDialog();
        DialogPane pane = new DialogPane();
        FXMLLoader loader = new FXMLLoader(ClientDialog.class.getResource("/com/studio/view/client-form.fxml"));
        loader.setController(form);
        try {
            pane.setContent(loader.load());
        } catch (IOException e) {
            Dialogs.showError(owner, "Не удалось открыть форму клиента", e);
            return Optional.empty();
        }
        form.role.getItems().setAll(ClientRole.values());
        if (original == null) {
            form.role.getSelectionModel().selectFirst();
        } else {
            form.fullName.setText(original.getFullName());
            form.email.setText(original.getEmail());
            form.phone.setText(original.getPhone());
            form.role.setValue(original.getRole());
        }
        Dialog<Client> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle(original == null ? "Новый клиент" : "Изменить клиента");
        dialog.setDialogPane(pane);
        pane.getStylesheets().add(ClientDialog.class.getResource("/com/studio/css/styles.css").toExternalForm());
        ButtonType save = new ButtonType("Сохранить", ButtonBar.ButtonData.OK_DONE);
        pane.getButtonTypes().addAll(save, ButtonType.CANCEL);
        dialog.setResultConverter(button -> null);
        Button button = (Button) pane.lookupButton(save);
        button.getStyleClass().add("button-primary");
        button.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            event.consume();
            String number = form.phone.getText().replaceAll("[ ()-]", "");
            Client client = new Client(form.fullName.getText().strip(), form.email.getText().strip(),
                    number, form.role.getValue());
            try {
                if (original == null) {
                    dialog.setResult(service.create(client));
                } else {
                    client.setId(original.getId());
                    service.update(client);
                    dialog.setResult(client);
                }
            } catch (RuntimeException e) {
                Dialogs.showError(pane.getScene().getWindow(), "Клиент не сохранён", e);
            }
        });
        return dialog.showAndWait();
    }
}
