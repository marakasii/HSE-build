package studying.build.gateway.submission.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import studying.build.contracts.http.ApiError;
import studying.build.gateway.submission.model.AssignmentReports;
import studying.build.gateway.submission.model.SubmissionReport;
import studying.build.gateway.submission.services.SubmissionService;

@RestController
@Tag(name = "Сдачи и отчёты")
@ApiResponse(responseCode = "400", description = "Некорректный запрос",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "502", description = "Некорректный ответ внутреннего сервиса",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "503", description = "Сервис недоступен",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "504", description = "Истекло время ожидания внутреннего сервиса",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
public class SubmissionController {
    private final SubmissionService service;

    public SubmissionController(SubmissionService service) {
        this.service = service;
    }

    @PostMapping(value = "/submissions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Сдать файл и сразу получить отчёт", description = "PASSED и FAILED возвращаются с HTTP 201.")
    @ApiResponse(responseCode = "201", description = "Файл и отчёт сохранены", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "413", description = "Файл больше 5 МиБ",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public SubmissionReport submit(@RequestPart("assignmentId") String assignmentId, @RequestPart("student") String student,
                                   @RequestPart("file") MultipartFile file) throws IOException {
        return service.submit(assignmentId, student, file.getOriginalFilename(), file.getBytes());
    }

    @PostMapping("/submissions/{id}/analysis")
    @Operation(summary = "Запустить проверку сохранённой сдачи", description = "Готовый отчёт возвращается повторно.")
    @ApiResponse(responseCode = "200", description = "Отчёт", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Сдача отсутствует",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public SubmissionReport runAnalysis(@PathVariable UUID id) {
        return service.runAnalysis(id);
    }

    @GetMapping("/submissions/{id}/report")
    @Operation(summary = "Получить отчёт по сдаче", description = "Если проверка ещё не завершена, статус PENDING.")
    @ApiResponse(responseCode = "200", description = "Отчёт или ожидание", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Сдача отсутствует",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public SubmissionReport report(@PathVariable UUID id) {
        return service.report(id);
    }

    @GetMapping("/assignments/{assignmentId}/reports")
    @Operation(summary = "Получить сводку и отчёты по заданию")
    @ApiResponse(responseCode = "200", description = "Сводка и список сдач", useReturnTypeSchema = true)
    public AssignmentReports assignmentReports(@PathVariable String assignmentId) {
        return service.assignmentReports(assignmentId);
    }

    @GetMapping(value = "/submissions/{id}/artifact", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @Operation(summary = "Скачать сохранённый артефакт")
    @ApiResponse(responseCode = "200", description = "Исходный файл", content = @Content(
            mediaType = MediaType.APPLICATION_OCTET_STREAM_VALUE, schema = @Schema(type = "string", format = "binary")))
    @ApiResponse(responseCode = "404", description = "Сдача отсутствует", content = @Content(
            mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ApiError.class)))
    public ResponseEntity<byte[]> artifact(@PathVariable UUID id) {
        var file = service.download(id);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header("X-Content-Type-Options", "nosniff")
                .headers(headers -> headers.setContentDisposition(
                        ContentDisposition.attachment().filename(file.filename(), StandardCharsets.UTF_8).build()))
                .body(file.bytes());
    }
}
