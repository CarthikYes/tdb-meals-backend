package com.tdb.meals.centre.api;

import com.tdb.meals.centre.api.CentreDtos.CentreResponse;
import com.tdb.meals.centre.api.CentreDtos.CreateCentreRequest;
import com.tdb.meals.centre.service.CentreService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/centres")
public class CentreController {

    private final CentreService centreService;

    public CentreController(CentreService centreService) {
        this.centreService = centreService;
    }

    @GetMapping
    public List<CentreResponse> listCentres() {
        return centreService.listAll();
    }

    @GetMapping("/{centreId}")
    public CentreResponse getCentre(@PathVariable Long centreId) {
        return centreService.getById(centreId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CentreResponse createCentre(@Valid @RequestBody CreateCentreRequest request) {
        return centreService.create(request);
    }
}
