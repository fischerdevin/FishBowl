package com.fishbowl.spending.receipt;

import com.fishbowl.spending.auth.CurrentUser;
import com.fishbowl.spending.transaction.TransactionRequest;
import com.fishbowl.spending.transaction.TransactionResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/receipts")
public class ReceiptController {

    private final ReceiptService receipts;

    public ReceiptController(ReceiptService receipts) {
        this.receipts = receipts;
    }

    @GetMapping
    public List<ReceiptResponse> list(@AuthenticationPrincipal CurrentUser user) {
        return receipts.list(user.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReceiptResponse upload(@AuthenticationPrincipal CurrentUser user, @RequestParam MultipartFile file)
            throws IOException {
        return receipts.upload(user.id(), file.getOriginalFilename(), file.getBytes());
    }

    @GetMapping("/{id}")
    public ReceiptResponse get(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        return receipts.get(user.id(), id);
    }

    /** The type comes from the file's own signature, and Spring Security adds nosniff to every response. */
    @GetMapping("/{id}/image")
    public ResponseEntity<byte[]> image(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        ReceiptRepository.File file = receipts.getFile(user.id(), id);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.contentType())).body(file.content());
    }

    @PostMapping("/{id}/confirm")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse confirm(
            @AuthenticationPrincipal CurrentUser user,
            @PathVariable Long id,
            @Valid @RequestBody TransactionRequest request) {
        return receipts.confirm(user.id(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        receipts.delete(user.id(), id);
    }
}
