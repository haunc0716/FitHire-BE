package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.auth.model.GoogleUserInfo;
import com.haunc0716.fithire.entity.User;

public interface UserService {

    User handleGoogleLogin(GoogleUserInfo googleUserInfo);

    User getActiveUserOrThrow(Long userId);
}
