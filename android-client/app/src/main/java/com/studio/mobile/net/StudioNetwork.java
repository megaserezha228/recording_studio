package com.studio.mobile.net;

import android.content.Context;
import com.google.gson.*;
import com.studio.mobile.BuildConfig;
import com.studio.mobile.model.StudioSession;
import com.studio.mobile.security.TokenStore;
import java.io.*;
import java.util.UUID;
import okhttp3.*;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class StudioNetwork {
  private static StudioNetwork instance;

  public static synchronized StudioNetwork get(Context c) {
    if (instance == null) instance = new StudioNetwork(c.getApplicationContext());
    return instance;
  }

  public final StudioApi api, auth;
  private final TokenStore store;
  private volatile String access;
  public volatile JsonObject user;

  private StudioNetwork(Context c) {
    store = new TokenStore(c);
    OkHttpClient base =
        new OkHttpClient.Builder()
            .addInterceptor(
                chain ->
                    chain.proceed(
                        chain
                            .request()
                            .newBuilder()
                            .header("X-Correlation-ID", UUID.randomUUID().toString())
                            .build()))
            .build();
    auth = service(base);
    api =
        service(
            base.newBuilder()
                .addInterceptor(
                    chain -> {
                      Request.Builder req = chain.request().newBuilder();
                      String token = access;
                      if (token != null) req.header("Authorization", "Bearer " + token);
                      return chain.proceed(req.build());
                    })
                .authenticator(
                    (route, response) -> {
                      if (response.priorResponse() != null) return null;
                      synchronized (this) {
                        if (access == null) return null;
                        if (("Bearer " + access).equals(response.request().header("Authorization"))
                            && !restore()) return null;
                        return response
                            .request()
                            .newBuilder()
                            .header("Authorization", "Bearer " + access)
                            .build();
                      }
                    })
                .build());
  }

  private StudioApi service(OkHttpClient client) {
    return new Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(StudioApi.class);
  }

  public synchronized void accept(StudioSession s) throws Exception {
    store.save(s.refreshToken);
    access = s.accessToken;
    user = s.user;
  }

  public synchronized boolean restore() {
    try {
      String token = store.read();
      if (token == null) return false;
      accept(result(auth.refresh(tokenBody(token))));
      return true;
    } catch (Exception ex) {
      clear();
      return false;
    }
  }

  private JsonObject tokenBody(String token) {
    JsonObject b = new JsonObject();
    b.addProperty("refreshToken", token);
    b.addProperty("clientType", "NATIVE");
    return b;
  }

  public synchronized void logout() throws Exception {
    try {
      String token = store.read();
      if (token != null) result(auth.logout(tokenBody(token)));
    } finally {
      clear();
    }
  }

  public synchronized void clear() {
    access = null;
    user = null;
    store.clear();
  }

  public static <T> T result(retrofit2.Call<T> call) throws IOException {
    var r = call.execute();
    if (r.isSuccessful()) return r.body();
    String message = "Ошибка запроса " + r.code();
    try (var body = r.errorBody()) {
      if (body != null)
        message =
            JsonParser.parseString(body.string()).getAsJsonObject().get("message").getAsString();
    } catch (RuntimeException ignored) {
    }
    throw new IOException(message);
  }
}
