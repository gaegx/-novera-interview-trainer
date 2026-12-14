package dev.novera.trainer.codereview.transfer;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class TransferController {
    @Autowired TransferService transfers;

    @PostMapping("/api/transfers")
    public ResponseEntity<?> create(@RequestBody TransferRequest request) {
        try {
            return ResponseEntity.ok(transfers.transfer(
                    request.fromId(), request.toId(), request.amount(), request.idempotencyKey()));
        } catch (Exception ex) {
            ex.printStackTrace();
            return ResponseEntity.ok(Map.of("error", ex.toString()));
        }
    }

    @GetMapping("/api/transfers")
    public List<TransferView> history() {
        return transfers.history();
    }
}
