package com.greenerp.procurement.evaluation;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/suppliers")
public class EvaluationController {

    private static final String USER_HEADER = "X-User";
    private static final String DEFAULT_USER = "system";

    private final SupplierEvaluationService evaluationService;

    public EvaluationController(SupplierEvaluationService evaluationService) {
        this.evaluationService = evaluationService;
    }

    @GetMapping("/evaluations")
    public List<EvaluationDtos.Evaluation> evaluations() {
        return evaluationService.evaluateAll();
    }

    @GetMapping("/{id}/evaluation")
    public EvaluationDtos.Evaluation evaluation(@PathVariable Long id) {
        return evaluationService.evaluate(id);
    }

    @GetMapping("/{id}/ratings")
    public List<EvaluationDtos.RatingResponse> ratings(@PathVariable Long id) {
        return evaluationService.listRatings(id);
    }

    @PostMapping("/{id}/ratings")
    @ResponseStatus(HttpStatus.CREATED)
    public EvaluationDtos.RatingResponse rate(
            @PathVariable Long id,
            @Valid @RequestBody EvaluationDtos.RatingRequest request,
            @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return evaluationService.addRating(id, request, user);
    }
}
