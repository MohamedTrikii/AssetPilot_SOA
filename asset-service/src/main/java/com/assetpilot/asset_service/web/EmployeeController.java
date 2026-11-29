package com.assetpilot.asset_service.web;

import com.assetpilot.asset_service.dto.EmployeeDtos.EmployeeRequest;
import com.assetpilot.asset_service.dto.EmployeeDtos.EmployeeResponse;
import com.assetpilot.asset_service.dto.ApiProblemResponse;
import com.assetpilot.asset_service.service.EmployeeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping("/api/v1/employees")
@Tag(name = "Employees", description = "Gestion des employés")
public class EmployeeController {

    private final EmployeeService employeeService;

    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @GetMapping
    @Operation(summary = "Lister les employés")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des employés",
                    content = @Content(mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = EmployeeResponse.class)))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public List<EmployeeResponse> list() {
        return employeeService.findAll().stream().map(EmployeeResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un employé")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Employé trouvé",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = EmployeeResponse.class))),
            @ApiResponse(responseCode = "404", description = "Employé introuvable",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public EmployeeResponse get(@PathVariable Long id) {
        return EmployeeResponse.from(employeeService.findById(id));
    }

    @PostMapping
    @Operation(summary = "Créer un employé")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Employé créé",
                    headers = @Header(name = org.springframework.http.HttpHeaders.LOCATION,
                            description = "URI de l'employé créé",
                            schema = @Schema(type = "string", example = "/api/v1/employees/1")),
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = EmployeeResponse.class))),
            @ApiResponse(responseCode = "400", description = "Champs requis, email ou JSON invalide",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "409", description = "Adresse email déjà utilisée",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public ResponseEntity<EmployeeResponse> create(@Valid @RequestBody EmployeeRequest request) {
        EmployeeResponse created = EmployeeResponse.from(employeeService.create(request));
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri()).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Mettre à jour un employé")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Employé mis à jour",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = EmployeeResponse.class))),
            @ApiResponse(responseCode = "400", description = "Champs, email ou JSON invalide",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "404", description = "Employé introuvable",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "409", description = "Adresse email déjà utilisée",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public EmployeeResponse update(@PathVariable Long id, @Valid @RequestBody EmployeeRequest request) {
        return EmployeeResponse.from(employeeService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un employé (sans affectation)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Employé supprimé"),
            @ApiResponse(responseCode = "404", description = "Employé introuvable",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "409", description = "L'employé possède des affectations",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class))),
            @ApiResponse(responseCode = "500", description = "Erreur interne",
                    content = @Content(mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemResponse.class)))
    })
    public void delete(@PathVariable Long id) {
        employeeService.delete(id);
    }
}
