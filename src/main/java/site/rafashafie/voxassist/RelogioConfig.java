package site.rafashafie.voxassist;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** O "hoje" da aplicação. Nos testes, é trocado por uma data fixa. */
@Configuration
class RelogioConfig {

    @Bean
    Clock relogio() {
        return Clock.system(ZoneId.of("America/Sao_Paulo"));
    }
}
