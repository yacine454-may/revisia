package dev.revisia.user.web;

import dev.revisia.common.security.CurrentUser;
import dev.revisia.common.storage.FileStorage;
import dev.revisia.user.dto.UserDto;
import dev.revisia.user.service.UserService;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;

@RestController
public class UserController {

    private final UserService userService;
    private final FileStorage storage;

    public UserController(UserService userService, FileStorage storage) {
        this.userService = userService;
        this.storage = storage;
    }

    @GetMapping("/api/users/me")
    public UserDto me(CurrentUser user) {
        return userService.get(user.id());
    }

    @PutMapping(value = "/api/users/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UserDto uploadAvatar(CurrentUser user, @RequestPart("file") MultipartFile file) {
        return userService.updateAvatar(user.id(), file);
    }

    /** Multimédia : sert les avatars (public, pour pouvoir être utilisé dans une balise img). */
    @GetMapping("/api/media/avatars/{file}")
    public ResponseEntity<Resource> avatar(@PathVariable String file) {
        return ResponseEntity.ok()
                .contentType(storage.mediaType(file))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7)))
                .body(storage.load(UserService.AVATAR_FOLDER, file));
    }
}
