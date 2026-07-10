package ru.hbb.authmax.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;

/**
 * S3 client/presigner beans for the avatar feature, wired to Yandex Object Storage.
 * Created only when {@code app.avatar.enabled=true}, so environments (and most tests)
 * that leave the feature off need no AWS credentials.
 */
@Configuration
@ConditionalOnProperty(prefix = "app.avatar", name = "enabled", havingValue = "true")
public class AvatarS3Config {

    @Bean
    public S3Client avatarS3Client(AvatarProperties props) {
        return S3Client.builder()
                .endpointOverride(URI.create(props.getS3().getEndpoint()))
                .region(Region.of(props.getS3().getRegion()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(props.getS3().getAccessKey(), props.getS3().getSecretKey())))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }

    @Bean
    public S3Presigner avatarS3Presigner(AvatarProperties props) {
        return S3Presigner.builder()
                .endpointOverride(URI.create(props.getS3().getEndpoint()))
                .region(Region.of(props.getS3().getRegion()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(props.getS3().getAccessKey(), props.getS3().getSecretKey())))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }
}
