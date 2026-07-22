package com.trainer.msdemo.auth;

import java.util.List;

/** Simple in-memory user record (no database, so the demo runs anywhere). */
public record User(String username, String passwordHash, List<String> roles) {}
