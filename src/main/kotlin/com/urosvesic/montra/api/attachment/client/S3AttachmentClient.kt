package com.urosvesic.montra.api.attachment.client

import com.urosvesic.montra.api.attachment.config.AttachmentProperties
import org.springframework.stereotype.Component
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import java.net.URL

@Component
class S3AttachmentClient(
    private val presigner: S3Presigner,
    private val properties: AttachmentProperties,
) {
    /** The browser must send the same Content-Type header it was signed with. */
    fun presignPut(
        key: String,
        contentType: String,
    ): URL =
        presigner
            .presignPutObject { p ->
                p
                    .signatureDuration(properties.urlTtl)
                    .putObjectRequest {
                        it
                            .bucket(properties.bucket)
                            .key(key)
                            .contentType(contentType)
                    }
            }.url()

    fun presignGet(
        bucket: String,
        key: String,
    ): URL =
        presigner
            .presignGetObject { p ->
                p
                    .signatureDuration(properties.urlTtl)
                    .getObjectRequest { it.bucket(bucket).key(key) }
            }.url()
}
