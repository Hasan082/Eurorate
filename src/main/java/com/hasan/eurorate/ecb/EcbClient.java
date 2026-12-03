package com.hasan.eurorate.ecb;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class EcbClient {
    private final RestClient ecbRestClient;
    private final EcbProperties ecbProperties;

    public EcbClient(RestClient ecbRestClient, EcbProperties ecbProperties) {
        this.ecbRestClient = ecbRestClient;
        this.ecbProperties = ecbProperties;
    }

    public String fetchDailyXml(){
        return fetchXml(ecbProperties.url());
    }

    public String fetchLast90DaysXml(){
        return fetchXml(ecbProperties.historyUrl());
    }

    public String fetchXml(String url){
        String body;
        try{
            body = ecbRestClient.get()
                    .uri(url)
                    .accept(MediaType.APPLICATION_XML, MediaType.TEXT_XML)
                    .retrieve()
                    .body(String.class);
        }catch (RestClientException e){
            throw new EcbUnavailableException("Could not fetch ECB rates", e);
        }
        if (body == null || body.isBlank()){
            throw new EcbUnavailableException("ECB returned an empty response");
        }
        return body;
    }

}
