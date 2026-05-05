package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.auth.model.GoogleUserInfo;
import com.haunc0716.fithire.entity.User;
import java.util.List;

public interface UserService {

    User handleGoogleLogin(GoogleUserInfo googleUserInfo);

    User getActiveUserOrThrow(Long userId);

    User updateProfile(Long userId, String fullName, String avatarUrl);

    List<User> getAllUsersForAdmin();
}
