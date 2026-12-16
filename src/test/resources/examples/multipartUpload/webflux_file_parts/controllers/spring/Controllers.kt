package examples.multipartUpload.controllers

import examples.multipartUpload.models.FileMetadata
import examples.multipartUpload.models.JsonPayload
import examples.multipartUpload.models.SimpleUploadResult
import examples.multipartUpload.models.UploadResult
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.codec.multipart.FilePart
import org.springframework.stereotype.Controller
import org.springframework.validation.`annotation`.Validated
import org.springframework.web.bind.`annotation`.RequestMapping
import org.springframework.web.bind.`annotation`.RequestMethod
import org.springframework.web.bind.`annotation`.RequestParam
import org.springframework.web.bind.`annotation`.RequestPart
import javax.validation.Valid
import kotlin.Double
import kotlin.String
import kotlin.Unit
import kotlin.collections.List

@Controller
@Validated
@RequestMapping("")
public interface JsonController {
    /**
     *
     *
     * @param request
     * @param details
     * @param optionalRequest
     * @param template
     */
    @RequestMapping(
        value = ["/json"],
        produces = [],
        method = [RequestMethod.POST],
        consumes = ["multipart/form-data"],
    )
    public suspend fun uploadJson(
        @RequestPart(value = "request", required = true) @Valid request: JsonPayload,
        @RequestPart(value = "details", required = false) @Valid details: JsonPayload?,
        @RequestPart(value = "optionalRequest", required = false) @Valid optionalRequest: JsonPayload?,
        @RequestPart(value = "template", required = true) @Valid template: FilePart,
    ): ResponseEntity<Unit>
}

@Controller
@Validated
@RequestMapping("")
public interface ApiUploadController {
    /**
     * Upload a file with metadata
     *
     * @param file The file to upload
     * @param metadata
     * @param tags Optional tags for the file
     * @param version
     */
    @RequestMapping(
        value = ["/api/upload"],
        produces = ["application/json"],
        method = [RequestMethod.POST],
        consumes = ["multipart/form-data"],
    )
    public suspend fun uploadFile(
        @RequestPart(value = "file", required = true) @Valid `file`: FilePart,
        @RequestPart(value = "metadata", required = true) @Valid metadata: FileMetadata,
        @RequestPart(value = "tags", required = false) tags: List<String>?,
        @RequestParam(value = "version", required = false) @Valid version: Double?,
    ): ResponseEntity<UploadResult>
}

@Controller
@Validated
@RequestMapping("")
public interface ApiUploadSimpleController {
    /**
     * Upload a single file without metadata
     *
     * @param file The file to upload
     */
    @RequestMapping(
        value = ["/api/upload-simple"],
        produces = ["application/json"],
        method = [RequestMethod.POST],
        consumes = ["multipart/form-data"],
    )
    public suspend fun uploadSingleFile(
        @RequestPart(value = "file", required = true) @Valid `file`: FilePart,
    ): ResponseEntity<SimpleUploadResult>
}

@Controller
@Validated
@RequestMapping("")
public interface ApiUploadMultipleController {
    /**
     * Upload multiple files with shared metadata
     *
     * @param files Multiple files to upload
     * @param commonMetadata
     * @param description Description for all files
     */
    @RequestMapping(
        value = ["/api/upload-multiple"],
        produces = ["application/json"],
        method = [RequestMethod.POST],
        consumes = ["multipart/form-data"],
    )
    public suspend fun uploadMultipleFiles(
        @RequestPart(value = "files", required = true) files: List<FilePart>,
        @RequestPart(value = "commonMetadata", required = true) @Valid commonMetadata: FileMetadata,
        @RequestParam(value = "description", required = false) @Valid description: String?,
    ): ResponseEntity<List<UploadResult>>
}
