package com.haunc0716.fithire.configuration;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

@Configuration
public class RestTemplateConfig {

    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }

    @Bean
    @Qualifier("geminiRestTemplate")
    public RestTemplate geminiRestTemplate(
            CvGeminiProperties cvGeminiProperties
    ) {
        return buildTimeoutRestTemplate(
                cvGeminiProperties.getTimeoutMs()
        );
    }

    @Bean
    @Qualifier("openAiRestTemplate")
    public RestTemplate openAiRestTemplate(
            InterviewOpenAiProperties interviewOpenAiProperties
    ) {
        return buildTimeoutRestTemplate(
                interviewOpenAiProperties.getTimeoutMs()
        );
    }

    @Bean
    @Qualifier("voiceRestTemplate")
    public RestTemplate voiceRestTemplate(
            InterviewVoiceProperties interviewVoiceProperties
    ) {
        return buildTimeoutRestTemplate(
                interviewVoiceProperties.getTimeoutMs()
        );
    }

    @Bean
    @Qualifier("sttRestTemplate")
    public RestTemplate sttRestTemplate(
            SpeechToTextProperties speechToTextProperties
    ) {
        return buildTimeoutRestTemplate(
                speechToTextProperties.getTimeoutMs()
        );
    }

    private RestTemplate buildTimeoutRestTemplate(
            int timeoutMs
    ) {
        SimpleClientHttpRequestFactory requestFactory =
                new SimpleClientHttpRequestFactory();

        requestFactory.setConnectTimeout(timeoutMs);
        requestFactory.setReadTimeout(timeoutMs);

        return new RestTemplate(requestFactory);
    }
}
