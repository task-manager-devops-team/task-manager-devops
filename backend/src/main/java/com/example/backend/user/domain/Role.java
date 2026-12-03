package com.example.backend.user.domain;

/** Rôle d'un utilisateur : il est écrit dans le jeton JWT (claim "role"). */
public enum Role {
    CHEF_PROJET,
    MEMBRE
}
