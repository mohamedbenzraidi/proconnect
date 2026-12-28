package com.mohamedbenzraidi.proconnect.profile.avatar;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AvatarRepository extends JpaRepository<Avatar, UUID> {}
