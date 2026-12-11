package com.campus.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper; import com.campus.trade.common.ApiException; import com.campus.trade.dto.*; import com.campus.trade.entity.User; import com.campus.trade.mapper.UserMapper; import com.campus.trade.security.JwtService;
import org.springframework.dao.DuplicateKeyException; import org.springframework.security.crypto.password.PasswordEncoder; import org.springframework.stereotype.Service;

@Service public class AuthService {
    private final UserMapper users; private final PasswordEncoder encoder; private final JwtService jwt;
    public AuthService(UserMapper users,PasswordEncoder encoder,JwtService jwt){this.users=users;this.encoder=encoder;this.jwt=jwt;}
    public AuthResponse register(RegisterRequest req){ if(users.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername,req.username()))>0) throw ApiException.badRequest("Username is already registered"); User u=new User();u.setUsername(req.username());u.setPasswordHash(encoder.encode(req.password()));u.setNickname(req.nickname());u.setCreditScore(100); try{users.insert(u);}catch(DuplicateKeyException ex){throw ApiException.badRequest("Username is already registered");} return response(u); }
    public AuthResponse login(LoginRequest req){User u=users.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername,req.username()));if(u==null||!encoder.matches(req.password(),u.getPasswordHash()))throw new ApiException(org.springframework.http.HttpStatus.UNAUTHORIZED,"INVALID_CREDENTIALS","Invalid username or password");return response(u);}
    private AuthResponse response(User u){return new AuthResponse(jwt.issue(u.getId()),u.getId(),u.getUsername(),u.getNickname());}
}
