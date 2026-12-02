package com.mymonkmindset.monk.dto;

import java.util.HashMap;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@AllArgsConstructor
@NoArgsConstructor
@ToString
@Data
@Builder
public class SigninDto {
    public String id;
    public String website;
    public String role;
    public String fullname;
    public String bids;
    public HashMap<String, String> permission;
    public String token;
    public String def_home_page;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getWebsite() {
        return website;
    }

    public void setWebsite(String website) {
        this.website = website;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getFullname() {
        return fullname;
    }

    public void setFullname(String fullname) {
        this.fullname = fullname;
    }

    public String getBids() {
        return bids;
    }

    public void setBids(String bids) {
        this.bids = bids;
    }

    public HashMap<String, String> getPermission() {
        return permission;
    }

    public void setPermission(HashMap<String, String> permission) {
        this.permission = permission;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getDef_home_page() {
        return def_home_page;
    }

    public void setDef_home_page(String def_home_page) {
        this.def_home_page = def_home_page;
    }
}
