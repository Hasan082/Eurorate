package com.hasan.eurorate.ecb;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class EcbClient {
    private final RestClient restClient;
    private final EcbProperties ecbProperties;

    public EcbClient(RestClient restClient, EcbProperties ecbProperties) {
        this.restClient = restClient;
        this.ecbProperties = ecbProperties;
    }

    public String fetchDailyXml(){
        String body;
        try{
            body = restClient.get()
                    .uri(ecbProperties.url())
                    .accept(MediaType.APPLICATION_XML, MediaType.TEXT_XML)
                    .retrieve()
                    .body(String.class);
        }catch (RestClientException e){
            throw new EcbUnavailableException(e.getMessage());
        }
        if (body == null || body.isBlank()){
            throw new EcbUnavailableException("No data found");
        }
        return body;
    }



}
