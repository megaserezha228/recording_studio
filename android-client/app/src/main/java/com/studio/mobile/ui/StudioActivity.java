package com.studio.mobile.ui;

import static com.studio.mobile.net.StudioNetwork.result;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.*;
import com.google.gson.*;
import com.studio.mobile.R;
import com.studio.mobile.net.*;
import com.studio.mobile.util.StudioValues;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

public class StudioActivity extends AppCompatActivity {
  StudioNetwork network;
  StudioApi api;
  LinearLayout root, body;
  String screen = "";
  int revision = 0;
  final ExecutorService worker = Executors.newSingleThreadExecutor();
  OrderScreens orders;
  AdminScreens adminScreens;
  ActivityResultLauncher<String[]> openFile;
  ActivityResultLauncher<String> saveFile;

  @Override
  public void onCreate(Bundle state) {
    super.onCreate(state);
    setContentView(R.layout.screen);
    root = findViewById(R.id.root);
    ViewCompat.setOnApplyWindowInsetsListener(
        root,
        (v, i) -> {
          var bars = i.getInsets(WindowInsetsCompat.Type.systemBars());
          v.setPadding(24 + bars.left, 12 + bars.top, 24 + bars.right, 12 + bars.bottom);
          return i;
        });
    network = StudioNetwork.get(this);
    api = network.api;
    orders = new OrderScreens(this);
    adminScreens = new AdminScreens(this);
    openFile =
        registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
              if (uri != null && editor()) orders.preview(uri);
            });
    saveFile =
        registerForActivityResult(
            new ActivityResultContracts.CreateDocument("text/csv"),
            uri -> {
              if (uri != null && network.user != null) orders.export(uri);
            });
    start("loading", "Восстановление сессии", true);
    load(
        () -> network.user != null || network.restore(),
        ok -> {
          if (ok) signedIn();
          else login();
        });
  }

  @Override
  protected void onDestroy() {
    worker.shutdownNow();
    super.onDestroy();
  }

  static String s(JsonObject o, String k) {
    return o != null && o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : "";
  }

  static JsonObject object(String key, String value) {
    JsonObject o = new JsonObject();
    o.addProperty(key, value);
    return o;
  }

  boolean admin() {
    return "ADMIN".equals(s(network.user, "role"));
  }

  boolean editor() {
    return admin() || "EDITOR".equals(s(network.user, "role"));
  }

  void start(String name, String title, boolean scroll) {
    revision++;
    screen = name;
    root.removeAllViews();
    TextView header = new TextView(this);
    header.setText(title);
    header.setTextSize(24);
    root.addView(header);
    if (scroll) {
      ScrollView sv = new ScrollView(this);
      root.addView(sv);
      body = new LinearLayout(this);
      body.setOrientation(1);
      sv.addView(body);
    } else body = root;
  }

  void text(String msg) {
    TextView t = new TextView(this);
    t.setText(msg);
    t.setPadding(4, 8, 4, 8);
    body.addView(t);
  }

  void button(String name, Runnable action) {
    Button b = new Button(this);
    b.setText(name);
    body.addView(b);
    b.setOnClickListener(v -> action.run());
  }

  void message(String msg) {
    Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
  }

  void confirm(String title, Runnable yes) {
    new AlertDialog.Builder(this)
        .setMessage(title)
        .setNegativeButton("Отмена", null)
        .setPositiveButton("Подтвердить", (d, w) -> yes.run())
        .show();
  }

  <T> void load(Callable<T> task, Consumer<T> success) {
    int current = revision;
    worker.execute(
        () -> {
          try {
            T data = task.call();
            runOnUiThread(
                () -> {
                  if (!isDestroyed() && current == revision) success.accept(data);
                });
          } catch (Exception e) {
            runOnUiThread(
                () -> {
                  if (isDestroyed() || current != revision) return;
                  message(e.getMessage() == null ? "Ошибка соединения" : e.getMessage());
                  if (network.user == null && !screen.equals("login")) login();
                });
          }
        });
  }

  void run(retrofit2.Call<?> call, Runnable done) {
    load(() -> result(call), ignored -> done.run());
  }

  void login() {
    orders.reset();
    adminScreens.reset();
    start("login", "Вход в студию", true);
    EditText email = new EditText(this);
    email.setHint("Электронная почта");
    email.setInputType(33);
    body.addView(email);
    EditText pass = new EditText(this);
    pass.setHint("Пароль");
    pass.setInputType(129);
    pass.setSaveEnabled(false);
    body.addView(pass);
    button(
        "Войти",
        () -> {
          JsonObject input = object("email", email.getText().toString().trim());
          input.addProperty("password", pass.getText().toString());
          input.addProperty("clientType", "NATIVE");
          if (s(input, "email").isEmpty() || s(input, "password").isEmpty()) {
            message("Введите почту и пароль");
            return;
          }
          load(
              () -> {
                network.accept(result(network.auth.login(input)));
                return true;
              },
              ok -> signedIn());
        });
  }

  void signedIn() {
    if (network.user.get("temporary").getAsBoolean()) {
      start("temporary", "Требуется сменить пароль", true);
      button("Сменить пароль", this::password);
      button("Выйти", this::logout);
      password();
    } else menu();
  }

  void password() {
    StudioForm f = new StudioForm(this);
    f.text("currentPassword", "Текущий пароль", "", true);
    f.text("newPassword", "Новый пароль", "", true);
    f.show(
        "Смена пароля",
        o -> {
          if (!StudioValues.password(s(o, "newPassword")))
            throw new IllegalArgumentException(
                "Нужно минимум 12 символов, буквы и цифры, до 72 байт");
          load(
              () -> {
                result(api.password(o));
                network.clear();
                return true;
              },
              ok -> {
                login();
                message("Пароль изменён");
              });
        });
  }

  void logout() {
    load(
        () -> {
          network.logout();
          return true;
        },
        ok -> login());
  }

  void menu() {
    start("menu", "Студия звукозаписи", true);
    text(
        s(network.user, "name")
            + " · "
            + s(network.user, "email")
            + " · "
            + StudioValues.label(s(network.user, "role")));
    button("Заказы", orders::list);
    button("Аналитика", this::analytics);
    button("Клиенты", adminScreens::clients);
    if (admin()) {
      button("Пользователи", adminScreens::users);
      button("Аудит", adminScreens::audit);
    }
    button("Смена пароля", this::password);
    button("Выход", this::logout);
  }

  private void analytics() {
    start("analytics", "Аналитика", true);
    load(
        () -> result(api.summary()),
        o -> {
          String[] keys = {
            "total",
            "active",
            "archived",
            "paid",
            "average_hours",
            "clients",
            "statuses",
            "workloads"
          };
          String[] names = {
            "Всего",
            "Активные",
            "Архивные",
            "Оплачены",
            "Среднее число часов",
            "По клиентам",
            "По статусам",
            "По длительности"
          };
          for (int i = 0; i < keys.length; i++) {
            JsonElement v = o.get(keys[i]);
            if (v.isJsonArray()) {
              text(names[i]);
              for (JsonElement row : v.getAsJsonArray()) {
                JsonObject g = row.getAsJsonObject();
                text(StudioValues.label(s(g, "label")) + " — " + s(g, "count"));
              }
            } else text(names[i] + " — " + v.getAsString());
          }
        });
  }

  @Override
  public void onBackPressed() {
    if (screen.equals("card")) orders.list();
    else if (network.user != null
        && !screen.equals("menu")
        && !screen.equals("temporary")
        && !screen.equals("loading")) signedIn();
    else super.onBackPressed();
  }
}
