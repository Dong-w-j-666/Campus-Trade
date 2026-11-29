package com.campustrade.admin;

import com.campustrade.auth.CurrentUser;
import com.campustrade.auth.LoginRequired;
import com.campustrade.common.PageResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@LoginRequired
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/overview")
    public AdminOverviewView overview(HttpServletRequest request) {
        return adminService.overview(CurrentUser.id(request));
    }

    @GetMapping("/goods")
    public PageResult<AdminGoodsView> goods(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request
    ) {
        return adminService.goods(
                CurrentUser.id(request),
                keyword,
                status,
                page,
                size
        );
    }

    @PostMapping("/goods/{goodsId}/off-shelf")
    public AdminGoodsView takeOffShelf(
            @PathVariable long goodsId,
            @Valid @RequestBody AdminGoodsActionRequest body,
            HttpServletRequest request
    ) {
        return adminService.takeOffShelf(
                goodsId,
                CurrentUser.id(request),
                body.reason()
        );
    }

    @GetMapping("/users")
    public PageResult<AdminUserView> users(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String roleCode,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request
    ) {
        return adminService.users(
                CurrentUser.id(request),
                keyword,
                status,
                roleCode,
                page,
                size
        );
    }

    @PostMapping("/users/{userId}/status")
    public AdminUserView changeUserStatus(
            @PathVariable long userId,
            @Valid @RequestBody AdminUserStatusRequest body,
            HttpServletRequest request
    ) {
        return adminService.changeUserStatus(
                userId,
                CurrentUser.id(request),
                body.status(),
                body.reason()
        );
    }

    @GetMapping("/categories")
    public List<AdminCategoryView> categories(HttpServletRequest request) {
        return adminService.categories(CurrentUser.id(request));
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminCategoryView createCategory(
            @Valid @RequestBody SaveCategoryRequest body,
            HttpServletRequest request
    ) {
        return adminService.createCategory(CurrentUser.id(request), body);
    }

    @PutMapping("/categories/{categoryId}")
    public AdminCategoryView updateCategory(
            @PathVariable long categoryId,
            @Valid @RequestBody SaveCategoryRequest body,
            HttpServletRequest request
    ) {
        return adminService.updateCategory(
                categoryId,
                CurrentUser.id(request),
                body
        );
    }
}
