package com.studio.ui;

import com.studio.model.OrderStatus;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.layout.Region;

public class StatusBadgeCell<S> extends TableCell<S, OrderStatus> {

    private final Label badge = new Label();

    public StatusBadgeCell() {
        
        badge.setMinWidth(Region.USE_PREF_SIZE);
    }

    public static String styleClass(OrderStatus status) {
        return "status-" + status.name().toLowerCase().replace('_', '-');
    }

    @Override
    protected void updateItem(OrderStatus status, boolean empty) {
        super.updateItem(status, empty);
        if (empty || status == null) {
            setGraphic(null);
            setText(null);
            return;
        }
        badge.setText(status.getTitle());
        badge.getStyleClass().setAll("label", "status-badge", styleClass(status));
        setGraphic(badge);
        setText(null);
    }
}
