package com.studio.mobile.net;

import com.google.gson.*;
import com.studio.mobile.model.StudioOrder;
import com.studio.mobile.model.StudioSession;
import java.util.Map;
import okhttp3.*;
import retrofit2.Call;
import retrofit2.http.*;

public interface StudioApi {
  @POST("auth/login")
  Call<StudioSession> login(@Body JsonObject credentials);

  @POST("auth/refresh")
  Call<StudioSession> refresh(@Body JsonObject token);

  @POST("auth/logout")
  Call<Void> logout(@Body JsonObject token);

  @GET("auth/me")
  Call<JsonObject> me();

  @POST("auth/password")
  Call<Void> password(@Body JsonObject change);

  @GET("analytics/summary")
  Call<JsonObject> summary();

  @GET("orders")
  Call<StudioOrder.Page> orders(@QueryMap Map<String, String> filters);

  @GET("orders/{id}")
  Call<StudioOrder> order(@Path("id") String id);

  @POST("orders")
  Call<JsonObject> createOrder(@Body JsonObject order);

  @PUT("orders/{id}")
  Call<JsonObject> editOrder(@Path("id") String id, @Body JsonObject order);

  @DELETE("orders/{id}")
  Call<JsonObject> archive(@Path("id") String id, @Query("version") long version);

  @POST("orders/{id}/restore")
  Call<JsonObject> restore(@Path("id") String id, @Query("version") long version);

  @DELETE("orders/{id}/permanent")
  Call<Void> delete(@Path("id") String id, @Query("version") long version);

  @POST("orders/bulk")
  Call<JsonObject> bulk(@Body JsonObject operation);

  @GET("orders/{id}/notes")
  Call<JsonArray> notes(@Path("id") String id);

  @POST("orders/{id}/notes")
  Call<JsonElement> addNote(@Path("id") String id, @Body JsonObject note);

  @PUT("orders/{id}/notes/{note}")
  Call<JsonElement> editNote(
      @Path("id") String id, @Path("note") String note, @Body JsonObject body);

  @DELETE("orders/{id}/notes/{note}")
  Call<Void> deleteNote(@Path("id") String id, @Path("note") String note);

  @GET("clients")
  Call<JsonArray> clients();

  @POST("clients")
  Call<JsonElement> addClient(@Body JsonObject client);

  @PUT("clients/{id}")
  Call<JsonElement> editClient(@Path("id") String id, @Body JsonObject client);

  @GET("admin/users")
  Call<JsonObject> users(@Query("page") int page);

  @POST("admin/users")
  Call<JsonElement> addUser(@Body JsonObject user);

  @PUT("admin/users/{id}")
  Call<JsonElement> editUser(@Path("id") String id, @Body JsonObject user);

  @POST("admin/users/{id}/reset-password")
  Call<Void> reset(@Path("id") String id, @Body JsonObject password);

  @GET("admin/audit")
  Call<JsonObject> audit(@Query("q") String search, @Query("page") int page);

  @Multipart
  @POST("orders/import/preview")
  Call<JsonObject> preview(@Part MultipartBody.Part file, @Query("mode") String mode);

  @POST("orders/import/apply")
  Call<JsonObject> apply(@Body JsonObject preview);

  @Streaming
  @GET("orders/export")
  Call<ResponseBody> export(@QueryMap Map<String, String> filters);
}
