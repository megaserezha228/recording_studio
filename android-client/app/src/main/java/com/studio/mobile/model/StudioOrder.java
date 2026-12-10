package com.studio.mobile.model;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.List;

public class StudioOrder {
  public String id;
  public String code;
  public String title;
  public String description;
  public String status;
  public String type;
  public String priority;
  public int clientId;
  public String recordingDate;
  public int hours;
  public int price;
  public boolean paid;
  public boolean archived;
  public long version;
  public String workload;
  public List<String> tags;

  public JsonObject formValues() {
    return new Gson().toJsonTree(this).getAsJsonObject();
  }

  public static class Page {
    public List<StudioOrder> content;
    public int totalPages;
  }
}
