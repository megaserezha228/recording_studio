package com.studio.mobile.ui;

import static com.studio.mobile.net.StudioNetwork.result;
import static com.studio.mobile.ui.StudioActivity.*;
import static com.studio.mobile.util.StudioValues.*;

import android.app.AlertDialog;
import android.net.Uri;
import android.widget.*;
import androidx.recyclerview.widget.*;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.gson.*;
import com.studio.mobile.net.StudioApi;
import com.studio.mobile.ui.adapter.OrderAdapter;
import java.io.*;
import java.util.*;
import okhttp3.*;

class OrderScreens {
  final StudioActivity a;
  final StudioApi api;
  final Set<String> selected = new LinkedHashSet<>();
  final Map<String, String> filters = new HashMap<>();
  JsonArray clients = new JsonArray();
  int page;
  String mode = "NEW";

  OrderScreens(StudioActivity a) {
    this.a = a;
    api = a.api;
    reset();
  }

  void reset() {
    page = 0;
    selected.clear();
    filters.clear();
    filters.put("archived", "false");
    clients = new JsonArray();
  }

  void list() {
    a.start("orders", "Заказы на запись", false);
    a.button("Поиск и фильтры", this::filter);
    Button actions = new Button(a);
    actions.setText("Действия с заказами");
    a.body.addView(actions);
    actions.setOnClickListener(
        v -> {
          PopupMenu menu = new PopupMenu(a, actions);
          menu.inflate(com.studio.mobile.R.menu.order_actions);
          menu.getMenu().setGroupVisible(com.studio.mobile.R.id.editor_actions, a.editor());
          menu.setOnMenuItemClickListener(
              item -> {
                int id = item.getItemId();
                if (id == com.studio.mobile.R.id.new_order) form(new JsonObject());
                else if (id == com.studio.mobile.R.id.bulk_orders) bulk();
                else if (id == com.studio.mobile.R.id.import_orders)
                  new AlertDialog.Builder(a)
                      .setItems(
                          new String[] {"Только новые", "Обновлять по коду"},
                          (dialog, index) -> {
                            mode = index == 0 ? "NEW" : "UPSERT";
                            a.openFile.launch(new String[] {"*/*"});
                          })
                      .show();
                else a.saveFile.launch("orders.csv");
                return true;
              });
          menu.show();
        });
    Map<String, String> query = new HashMap<>(filters);
    query.put("page", String.valueOf(page));
    query.put("size", "10");
    a.load(
        () -> result(api.orders(query)),
        data -> {
          int total = data.totalPages;
          LinearLayout paging = new LinearLayout(a);
          a.body.addView(paging);
          Button prev = new Button(a);
          prev.setText("Назад");
          prev.setEnabled(page > 0);
          paging.addView(prev);
          prev.setOnClickListener(
              v -> {
                page--;
                list();
              });
          TextView count = new TextView(a);
          count.setText((page + 1) + " / " + Math.max(total, 1));
          paging.addView(count);
          Button next = new Button(a);
          next.setText("Далее");
          next.setEnabled(page + 1 < total);
          paging.addView(next);
          next.setOnClickListener(
              v -> {
                page++;
                list();
              });
          SwipeRefreshLayout swipe = new SwipeRefreshLayout(a);
          a.body.addView(swipe, new LinearLayout.LayoutParams(-1, 0, 1));
          RecyclerView recycler = new RecyclerView(a);
          swipe.addView(recycler);
          recycler.setLayoutManager(new LinearLayoutManager(a));
          recycler.setAdapter(new OrderAdapter(data.content, selected, a.editor(), this::card));
          swipe.setOnRefreshListener(this::list);
        });
  }

  private void filter() {
    a.load(
        () -> result(api.clients()),
        rows -> {
          clients = rows;
          StudioForm f = new StudioForm(a);
          for (String[] field :
              new String[][] {
                {"q", "Поиск по коду, названию и описанию"}, {"tag", "Тег"}, {"hours", "Часы"}
              }) f.text(field[0], field[1], filters.getOrDefault(field[0], ""), false);
          clientChoice(f, filters.getOrDefault("clientId", ""), true);
          f.choice(
              "status",
              "Статус",
              filters.get("status"),
              "",
              "CREATED",
              "CONFIRMED",
              "IN_PROGRESS",
              "COMPLETED",
              "CANCELLED");
          f.choice(
              "workload", "Длительность", filters.get("workload"), "", "SHORT", "STANDARD", "LONG");
          f.choice("paid", "Оплачен", filters.get("paid"), "", "true", "false");
          f.choice("archived", "Архив", filters.get("archived"), "", "true", "false");
          f.choice("op", "Сравнение часов", filters.get("op"), "EQ", "GT", "GE", "LT", "LE");
          f.show(
              "Поиск и фильтры",
              o -> {
                if (!s(o, "hours").isEmpty()) Integer.parseInt(s(o, "hours"));
                filters.clear();
                for (var e : o.entrySet())
                  if (!e.getValue().getAsString().isEmpty())
                    filters.put(e.getKey(), e.getValue().getAsString());
                page = 0;
                list();
              });
        });
  }

  private void clientChoice(StudioForm f, String current, boolean all) {
    List<String> ids = new ArrayList<>(), names = new ArrayList<>();
    if (all) {
      ids.add("");
      names.add("Все");
    }
    for (JsonElement e : clients) {
      JsonObject c = e.getAsJsonObject();
      if (all || c.get("active").getAsBoolean() || current.equals(s(c, "id"))) {
        ids.add(s(c, "id"));
        names.add(s(c, "full_name"));
      }
    }
    f.options(
        "clientId", "Клиент", current, ids.toArray(new String[0]), names.toArray(new String[0]));
  }

  void card(String id) {
    a.start("card", "Карточка заказа", true);
    a.load(
        () -> result(api.order(id)),
        order -> {
          JsonObject o = order.formValues();
          a.text(s(o, "code") + " · " + s(o, "title"));
          a.text(s(o, "description"));
          a.text(label(s(o, "status")) + " · " + s(o, "type") + " · " + s(o, "priority"));
          a.text(s(o, "recordingDate") + " · " + s(o, "hours") + " ч · " + s(o, "price") + " ₽");
          a.text(
              "Оплачен: "
                  + label(s(o, "paid"))
                  + " · Архив: "
                  + label(s(o, "archived"))
                  + " · "
                  + label(s(o, "workload")));
          a.text("Теги: " + String.join(", ", tags(o)));
          a.load(
              () -> result(api.clients()),
              rows -> {
                clients = rows;
                for (JsonElement e : rows) {
                  var c = e.getAsJsonObject();
                  if (s(c, "id").equals(s(o, "clientId"))) a.text("Клиент: " + s(c, "full_name"));
                }
              });
          boolean archived = o.get("archived").getAsBoolean();
          long version = o.get("version").getAsLong();
          if (a.editor()) {
            a.button("Редактировать", () -> form(o));
            a.button(
                archived ? "Восстановить" : "В архив",
                () ->
                    a.run(
                        archived ? api.restore(id, version) : api.archive(id, version),
                        () -> card(id)));
            if (archived && a.admin())
              a.button(
                  "Удалить окончательно",
                  () ->
                      a.confirm(
                          "Удалить заказ?", () -> a.run(api.delete(id, version), this::list)));
            a.button("Добавить заметку", () -> note(id, new JsonObject()));
          }
          a.load(
              () -> result(api.notes(id)),
              notes -> {
                a.text("Заметки");
                for (JsonElement e : notes) {
                  JsonObject n = e.getAsJsonObject();
                  a.text(
                      (n.get("pinned").getAsBoolean() ? "📌 " : "")
                          + s(n, "author")
                          + " · "
                          + s(n, "created_at")
                          + "\n"
                          + s(n, "body"));
                  if (a.editor()) {
                    a.button("Изменить заметку", () -> note(id, n));
                    a.button(
                        "Удалить заметку",
                        () ->
                            a.confirm(
                                "Удалить заметку?",
                                () -> a.run(api.deleteNote(id, s(n, "id")), () -> card(id))));
                  }
                }
              });
        });
  }

  private List<String> tags(JsonObject o) {
    List<String> t = new ArrayList<>();
    if (o.has("tags")) for (JsonElement e : o.getAsJsonArray("tags")) t.add(e.getAsString());
    return t;
  }

  private void form(JsonObject o) {
    a.load(
        () -> result(api.clients()),
        rows -> {
          clients = rows;
          StudioForm f = new StudioForm(a);
          for (String[] item :
              new String[][] {
                {"code", "Код"},
                {"title", "Название"},
                {"description", "Описание"},
                {"recordingDate", "Дата ГГГГ-ММ-ДД"},
                {"hours", "Часы"}
              }) f.text(item[0], item[1], s(o, item[0]), true);
          clientChoice(f, s(o, "clientId"), false);
          f.choice("status", "Статус", s(o, "status"), STATUSES);
          f.choice(
              "type",
              "Вид записи",
              s(o, "type"),
              "SINGLE",
              "ALBUM",
              "JINGLE",
              "VOICEOVER",
              "MIXING");
          f.choice("priority", "Приоритет", s(o, "priority"), "LOW", "MEDIUM", "HIGH");
          f.choice("paid", "Оплачен", s(o, "paid"), "false", "true");
          f.text("tags", "Теги через запятую", String.join(", ", tags(o)), false);
          f.show(
              "Данные заказа",
              b -> {
                if (s(b, "clientId").isEmpty())
                  throw new IllegalArgumentException("Выберите клиента");
                java.time.LocalDate.parse(s(b, "recordingDate"));
                b.addProperty("hours", hours(s(b, "hours")));
                b.addProperty("clientId", b.get("clientId").getAsInt());
                b.addProperty("paid", b.get("paid").getAsBoolean());
                JsonArray tags = new JsonArray();
                for (String t : s(b, "tags").split(","))
                  if (!t.trim().isEmpty()) tags.add(t.trim());
                b.add("tags", tags);
                if (o.has("version")) b.add("version", o.get("version"));
                a.load(
                    () -> result(o.has("id") ? api.editOrder(s(o, "id"), b) : api.createOrder(b)),
                    saved -> card(s(saved, "id")));
              });
        });
  }

  private void note(String id, JsonObject n) {
    StudioForm f = new StudioForm(a);
    f.text("body", "Текст", s(n, "body"), true);
    f.choice("pinned", "Закрепить", s(n, "pinned"), "false", "true");
    f.show(
        "Заметка",
        b -> {
          b.addProperty("pinned", b.get("pinned").getAsBoolean());
          a.run(n.has("id") ? api.editNote(id, s(n, "id"), b) : api.addNote(id, b), () -> card(id));
        });
  }

  private void bulk() {
    if (selected.isEmpty()) {
      a.message("Отметьте заказы в списке");
      return;
    }
    StudioForm f = new StudioForm(a);
    f.choice("operation", "Операция", "", "ARCHIVE", "RESTORE", "STATUS", "ADD_TAG", "REMOVE_TAG");
    f.choice("status", "Новый статус", "", STATUSES);
    f.text("tag", "Тег", "", false);
    f.show(
        "Выбрано: " + selected.size(),
        o -> {
          JsonArray ids = new JsonArray();
          selected.forEach(ids::add);
          o.add("ids", ids);
          a.load(
              () -> result(api.bulk(o)),
              r -> {
                selected.clear();
                list();
                a.message(
                    "Успешно: "
                        + r.getAsJsonArray("success").size()
                        + " · ошибок: "
                        + r.getAsJsonArray("errors").size());
              });
        });
  }

  void preview(Uri uri) {
    a.load(
        () -> {
          byte[] bytes;
          try (InputStream in = a.getContentResolver().openInputStream(uri);
              ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) {
              if (out.size() + n > 2097152) throw new IOException("Максимум 2 МБ");
              out.write(buf, 0, n);
            }
            bytes = out.toByteArray();
          }
          return result(
              api.preview(
                  MultipartBody.Part.createFormData(
                      "file", "orders.csv", RequestBody.create(MediaType.get("text/csv"), bytes)),
                  mode));
        },
        p -> {
          String counts = "Корректных строк: " + s(p, "valid") + " · ошибочных: " + s(p, "invalid");
          if (p.get("invalid").getAsInt() != 0) {
            new AlertDialog.Builder(a)
                .setMessage(counts + "\n" + p.get("errors"))
                .setPositiveButton("Закрыть", null)
                .show();
            return;
          }
          a.confirm(
              counts + "\nПрименить импорт?",
              () -> a.run(api.apply(object("previewId", s(p, "previewId"))), this::list));
        });
  }

  void export(Uri uri) {
    Map<String, String> query = new HashMap<>(filters);
    a.load(
        () -> {
          try (ResponseBody response = result(api.export(query));
              InputStream in = response.byteStream();
              OutputStream out = a.getContentResolver().openOutputStream(uri, "wt")) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
          }
          return true;
        },
        ok -> a.message("CSV сохранён"));
  }
}
