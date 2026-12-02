package com.sucatanet.api;

import com.sucatanet.api.application.service.ReportService;
import com.sucatanet.api.infrastructure.config.FusoHorario;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Sobe a aplicação inteira (com H2 no lugar do MySQL) para pegar erros de configuração e de
 * injeção de dependências, que os testes unitários não enxergam e só apareceriam no deploy.
 */
@SpringBootTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:contexto;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class ApplicationContextTest {

    @Autowired
    private ReportService reportService;
    @Autowired
    private FusoHorario fusoHorario;

    @Test
    void aplicacaoSobeComTodosOsBeans() {
        assertThat(reportService).isNotNull();
        assertThat(fusoHorario.getZona().getId()).isEqualTo("America/Sao_Paulo");
    }
}
