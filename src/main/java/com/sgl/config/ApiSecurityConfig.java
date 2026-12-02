package com.sgl.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfigurationSource;

import com.sgl.model.enums.PapelSistema;
import com.sgl.repository.UnidadeRepository;
import com.sgl.repository.LaboratorioRepository;
import com.sgl.repository.UsuarioRepository;
import com.sgl.security.AuthenticatedUser;
import com.sgl.security.CurrentUser;
import com.sgl.security.JwtAuthenticationFilter;
import com.sgl.security.JwtService;
import com.sgl.security.SecurityErrorWriter;
import com.sgl.tenant.TenantRequestFilter;

import jakarta.servlet.http.HttpServletResponse;

/**
 * The HTTP security chain. Kept apart from {@link SecurityConfig} because it needs the JWT service
 * and repositories, which {@code @WebMvcTest} slices (they import SecurityConfig) do not load.
 */
@Configuration
@EnableWebSecurity
public class ApiSecurityConfig {

    private static final List<HttpMethod> GRAVACOES =
            List.of(HttpMethod.POST, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE);

    private final Environment environment;

    public ApiSecurityConfig(Environment environment) {
        this.environment = environment;
    }

    @Bean
    public SecurityFilterChain filterChain(
            HttpSecurity http,
            JwtService jwtService,
            UsuarioRepository usuarioRepository,
            LaboratorioRepository laboratorioRepository,
            UnidadeRepository unidadeRepository,
            CorsConfigurationSource corsConfigurationSource) throws Exception {

        // The H2 console is a local development aid only; everywhere else it stays behind a session.
        boolean devProfile = environment.acceptsProfiles(Profiles.of("dev"));

        http
            .csrf(csrf -> csrf.disable()) // Stateless Bearer tokens: no cookie for CSRF to ride on.
            .cors(cors -> cors.configurationSource(corsConfigurationSource))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(headers -> {
                headers.referrerPolicy(referrer ->
                        referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER));
                if (devProfile) {
                    headers.frameOptions(frame -> frame.disable()); // H2 console renders in an iframe.
                }
            })
            .authorizeHttpRequests(auth -> {
                auth.requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/auth/config").permitAll()
                    // Open here so outside dev/demo the missing controller answers 404, not 401; the
                    // controller itself enforces loopback-only access.
                    .requestMatchers("/api/v1/auth/dev/**").permitAll()
                    .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**", "/error").permitAll();
                if (devProfile) {
                    auth.requestMatchers("/h2-console/**").permitAll();
                }
                // A PENDENTE_VINCULACAO user may only ask "who am I" until an admin approves them.
                auth.requestMatchers(HttpMethod.GET, "/api/v1/auth/me").authenticated();
                // A listagem completa do catálogo pode conter produtos ainda sem estoque.
                // Restringir a consulta administrativa às mesmas funções que cadastram produtos.
                auth.requestMatchers(HttpMethod.GET, "/api/v1/produtos/catalogo").access(
                        AuthorizationManagers.allOf(
                                AuthorityAuthorizationManager.hasAuthority(
                                        JwtAuthenticationFilter.ACTIVE_AUTHORITY),
                                AuthorityAuthorizationManager.hasAnyRole(
                                        PapelSistema.ADMINISTRADOR_LOCAL.name(), PapelSistema.ADMINISTRADOR_GERAL.name())));
                autorizarGravacoes(auth);
                auth.anyRequest().hasAuthority(JwtAuthenticationFilter.ACTIVE_AUTHORITY);
            })
            .exceptionHandling(exceptions -> exceptions
                .authenticationEntryPoint((request, response, ex) ->
                        SecurityErrorWriter.write(response, HttpServletResponse.SC_UNAUTHORIZED,
                                SecurityErrorWriter.NAO_AUTENTICADO))
                .accessDeniedHandler((request, response, ex) ->
                        SecurityErrorWriter.write(response, HttpServletResponse.SC_FORBIDDEN, accessDeniedCode())))
            .addFilterBefore(new JwtAuthenticationFilter(jwtService, usuarioRepository, laboratorioRepository),
                    UsernamePasswordAuthenticationFilter.class)
            // After authorization: the tenant is resolved only for requests that are already allowed.
            .addFilterAfter(new TenantRequestFilter(unidadeRepository), AuthorizationFilter.class)
            .formLogin(form -> form.disable())
            .httpBasic(basic -> basic.disable());

        return http.build();
    }

    /**
     * Default-deny for writes: the web hides buttons per profile, but the API must not rely on that.
     * Every POST/PUT/PATCH/DELETE under /api/v1 needs a gestão profile unless listed here as stricter
     * (admin cadastros, Unidades) or as one of the few writes a solicitante screen performs. Service
     * checks stay in place as a second line. First match wins, so specific rules come before the
     * general one.
     */
    private static void autorizarGravacoes(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry auth) {
        AuthorizationManager<RequestAuthorizationContext> ativo =
                AuthorityAuthorizationManager.hasAuthority(JwtAuthenticationFilter.ACTIVE_AUTHORITY);
        AuthorizationManager<RequestAuthorizationContext> administradorGeral = AuthorizationManagers.allOf(
                ativo, AuthorityAuthorizationManager.hasRole(PapelSistema.ADMINISTRADOR_GERAL.name()));
        AuthorizationManager<RequestAuthorizationContext> administrador = AuthorizationManagers.allOf(
                ativo, AuthorityAuthorizationManager.hasAnyRole(
                        PapelSistema.ADMINISTRADOR_LOCAL.name(), PapelSistema.ADMINISTRADOR_GERAL.name()));
        AuthorizationManager<RequestAuthorizationContext> gestao = AuthorizationManagers.allOf(
                ativo, AuthorityAuthorizationManager.hasAnyRole(
                        PapelSistema.GESTOR.name(), PapelSistema.ADMINISTRADOR_LOCAL.name(), PapelSistema.ADMINISTRADOR_GERAL.name()));

        // A laboratory's team is managed by its responsável, who usually has no system role, so these
        // writes only need an active session here; EquipeLaboratorioService decides per laboratory.
        auth.requestMatchers("/api/v1/laboratorios/*/equipe", "/api/v1/laboratorios/*/equipe/**").access(ativo);
        // Equipamentos, manutenções e planos: mesmo caso da equipe. O responsável pelo laboratório
        // costuma não ter papel de sistema, e a regra geral de gravação (só gestão) o barrava antes
        // de chegar ao serviço. Aqui basta sessão ativa; quem decide, laboratório a laboratório, é
        // AcessoLaboratorioPolicy.exigirPodeGerir dentro dos serviços (gestão ou responsável).
        // A execução manual dos alertas fica em /api/v1/admin/** e continua só para o administrador geral.
        auth.requestMatchers(
                "/api/v1/equipamentos", "/api/v1/equipamentos/**",
                "/api/v1/manutencoes-equipamento/**",
                "/api/v1/planos-manutencao/**",
                "/api/v1/anexos-manutencao/**",
                // Reserva de equipamentos: aberta a qualquer pessoa ativa da unidade.
                "/api/v1/reservas/**").access(ativo);

        // Marking one's own notifications as read is a POST every active user makes (lab responsáveis
        // usually have no system role and are the main audience); NotificacaoService scopes it to the
        // session user, so the generic gestão write rule below must not catch it.
        auth.requestMatchers(HttpMethod.POST, "/api/v1/notificacoes/leitura", "/api/v1/notificacoes/*/leitura")
                .access(ativo);
        // Second layer for the admin-only endpoints; the controllers still check the role themselves.
        auth.requestMatchers("/api/v1/admin/**").access(administradorGeral);

        for (HttpMethod metodo : GRAVACOES) {
            auth.requestMatchers(metodo, "/api/v1/unidades", "/api/v1/unidades/**").access(administradorGeral)
                // Cadastros the web only offers on PERFIS_ADMIN routes (CadastrosAdminView and the
                // resíduo/solução catalogues); the resíduo correction is admin-only in ResiduoService too.
                .requestMatchers(metodo,
                        "/api/v1/laboratorios", "/api/v1/laboratorios/**",
                        "/api/v1/produtos", "/api/v1/produtos/**",
                        "/api/v1/classes-residuo", "/api/v1/classes-residuo/**",
                        "/api/v1/locais-armazenamento-residuo", "/api/v1/locais-armazenamento-residuo/**",
                        "/api/v1/modelos-residuo", "/api/v1/modelos-residuo/**",
                        "/api/v1/modelos-solucao", "/api/v1/modelos-solucao/**",
                        // Only the Projeto record itself: its prorrogações and código SEG
                        // corrections live in the gestão screen ProjetosGestaoView.
                        "/api/v1/projetos", "/api/v1/projetos/*",
                        "/api/v1/residuos/*/administrar").access(administrador);
        }
        // The only writes solicitante screens make: NovoPedidoView, NovaSolucaoView, InformarResiduoView.
        // Their services pin the acting user to the session user (CurrentUser.exigirProprioUsuario).
        auth.requestMatchers(HttpMethod.POST, "/api/v1/pedidos", "/api/v1/solucoes/pedidos", "/api/v1/residuos")
                .access(ativo);
        for (HttpMethod metodo : GRAVACOES) {
            auth.requestMatchers(metodo, "/api/v1/**").access(gestao);
        }
    }

    private static String accessDeniedCode() {
        return CurrentUser.find()
                .filter(AuthenticatedUser::isPendente)
                .map(user -> SecurityErrorWriter.USUARIO_PENDENTE)
                .orElse(SecurityErrorWriter.ACESSO_NEGADO);
    }
}
