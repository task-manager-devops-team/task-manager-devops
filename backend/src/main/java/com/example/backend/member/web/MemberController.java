package com.example.backend.member.web;

import com.example.backend.member.dto.MemberActiveRequest;
import com.example.backend.member.dto.MemberRequest;
import com.example.backend.member.dto.MemberResponse;
import com.example.backend.member.service.MemberService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/members")
public class MemberController {

    private final MemberService service;

    public MemberController(MemberService service) {
        this.service = service;
    }

    @GetMapping
    public List<MemberResponse> list() {
        return service.list();
    }

    @PostMapping
    public ResponseEntity<MemberResponse> create(@Valid @RequestBody MemberRequest request) {
        MemberResponse saved = service.create(request);
        return ResponseEntity.created(URI.create("/api/members/" + saved.id())).body(saved);
    }

    @PutMapping("/{id}")
    public MemberResponse update(@PathVariable Long id, @Valid @RequestBody MemberRequest request) {
        return service.update(id, request);
    }

    @PatchMapping("/{id}")
    public MemberResponse setActive(@PathVariable Long id, @Valid @RequestBody MemberActiveRequest request) {
        return service.setActive(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
