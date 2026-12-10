package com.studio.mobile.ui.adapter;

import android.view.*;
import android.widget.*;
import androidx.recyclerview.widget.RecyclerView;
import com.studio.mobile.model.StudioOrder;
import com.studio.mobile.util.StudioValues;
import java.util.*;
import java.util.function.Consumer;

public class OrderAdapter extends RecyclerView.Adapter<OrderAdapter.Row> {
  private final List<StudioOrder> orders;
  private final Set<String> selected;
  private final Consumer<String> open;
  private final boolean editable;

  public OrderAdapter(
      List<StudioOrder> orders, Set<String> selected, boolean editable, Consumer<String> open) {
    this.orders = orders;
    this.selected = selected;
    this.open = open;
    this.editable = editable;
  }

  static class Row extends RecyclerView.ViewHolder {
    final TextView title;
    final CheckBox check;

    Row(LinearLayout layout) {
      super(layout);
      check = new CheckBox(layout.getContext());
      layout.addView(check);
      title = new TextView(layout.getContext());
      title.setPadding(12, 22, 12, 22);
      layout.addView(title);
    }
  }

  public Row onCreateViewHolder(ViewGroup parent, int type) {
    return new Row(new LinearLayout(parent.getContext()));
  }

  public int getItemCount() {
    return orders.size();
  }

  public void onBindViewHolder(Row row, int pos) {
    StudioOrder o = orders.get(pos);
    String id = o.id;
    row.title.setText(
        o.code + " · " + o.title + "\n" + StudioValues.label(o.status) + " · " + o.hours + " ч");
    row.itemView.setOnClickListener(v -> open.accept(id));
    row.check.setVisibility(editable ? View.VISIBLE : View.GONE);
    row.check.setOnCheckedChangeListener(null);
    row.check.setChecked(selected.contains(id));
    row.check.setOnCheckedChangeListener(
        (b, on) -> {
          if (on) selected.add(id);
          else selected.remove(id);
        });
  }
}
