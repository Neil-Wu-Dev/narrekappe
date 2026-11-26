package com.narrekappe.backend.repositories.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GuestRows extends JpaRepository<Rows.Guest, UUID> {
    List<Rows.Guest> findAllByOrderByCreatedAt();
}

