package com.studio.api.domain;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name="clients")
public class Client {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Integer id;
    @Column(nullable=false, updatable=false)
    private UUID uuid = UUID.randomUUID();
    private String fullName;
    private String email;
    private String phone;
    @Enumerated(EnumType.STRING)
    private ClientRole role;
    private boolean active = true;

    public Client() {}

    public void edit(String name, String email, String phone, ClientRole role, boolean active) {
        this.fullName = name;
        this.email = email;
        this.phone = phone;
        this.role = role;
        this.active = active;
    }

    public UUID uuid() { return uuid; }
    public String fullName() { return fullName; }
    public String email() { return email; }
    public String phone() { return phone; }
    public ClientRole role() { return role; }
    public boolean active() { return active; }
}
