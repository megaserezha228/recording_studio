package com.studio.api.domain;

import jakarta.persistence.*;
import java.util.UUID;
import com.studio.api.domain.StudioTypes.ClientRole;

@Entity
@org.hibernate.annotations.SQLRestriction("deleted = false")
@Table(name = "clients")
public class StudioClient {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Integer id;
    public UUID uuid;
    @Column(name = "full_name")
    public String fullName;
    public String email;
    public String phone;
    @Enumerated(EnumType.STRING)
    public ClientRole role;
    public boolean active;
    public boolean deleted;
}
