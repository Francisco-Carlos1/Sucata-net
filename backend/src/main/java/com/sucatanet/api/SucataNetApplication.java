package com.sucatanet.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.TimeZone;

@SpringBootApplication
public class SucataNetApplication {
    public static void main(String[] args) {
        // Datas são gravadas em UTC em qualquer ambiente (o container do Render já roda em UTC).
        // A conversão para o horário de Brasília acontece na API e nos relatórios (ver FusoHorario).
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(SucataNetApplication.class, args);
    }
}
