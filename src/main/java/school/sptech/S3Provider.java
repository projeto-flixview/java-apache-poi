package school.sptech;

import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.core.sync.ResponseTransformer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class S3Provider {

    private final AwsCredentialsProvider credentials;

    public S3Provider() {
        this.credentials = DefaultCredentialsProvider.create();
    }

    public S3Client getS3Client() {
        return S3Client.builder()
                .region(Region.US_EAST_1)
                .credentialsProvider(credentials)
                .build();
    }

    public Path baixarArquivo(String bucket, String chave) throws IOException {

        Path arquivo = Files.createTempFile("flixview-", ".xlsx");

        try (S3Client s3 = getS3Client()) {

            Files.delete(arquivo);

            s3.getObject(
                    GetObjectRequest.builder()
                            .bucket(bucket)
                            .key(chave)
                            .build(),
                    ResponseTransformer.toFile(arquivo)
            );

            return arquivo;

        } catch (RuntimeException | IOException e) {

            Files.deleteIfExists(arquivo);
            throw e;
        }
    }
}
