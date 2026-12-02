package com.casaforno.casa_forno;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.casaforno.casa_forno.models.Usuario;
import com.casaforno.casa_forno.repositories.UsuarioRepository;

import java.util.UUID;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityAccessTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarios;

    @Test
    void anonymousUserIsRedirectedToLoginForAdminView() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void anonymousUserIsRedirectedToLoginForClientView() throws Exception {
        mockMvc.perform(get("/cliente/index"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void anonymousApiRequestReceivesUnauthorizedStatus() throws Exception {
        mockMvc.perform(get("/api/reservas"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "CLIENTE")
    void clientIsRedirectedToClientHomeFromAdminView() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cliente/index"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void administratorIsRedirectedToAdminHomeFromClientView() throws Exception {
        mockMvc.perform(get("/cliente/index"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"));
    }

    @Test
    @WithMockUser(roles = "CLIENTE")
    void clientCanOpenClientHome() throws Exception {
        mockMvc.perform(get("/cliente/index"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Casa Forno")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("meta name=\"_csrf\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("logoutClienteForm")))
                .andExpect(header().string("Cache-Control",
                        org.hamcrest.Matchers.containsString("no-store")));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void administratorCanOpenAdminView() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "CLIENTE")
    void clientCannotCreateCategories() throws Exception {
        mockMvc.perform(post("/api/categorias").with(csrf())
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @Transactional
    void successfulLoginPersistsClientSession() throws Exception {
        String correo = "security-" + UUID.randomUUID() + "@example.test";
        String clave = "cliente123";
        Usuario usuario = new Usuario();
        usuario.setNombre("Cliente de prueba");
        usuario.setCorreo(correo);
        usuario.setClave(clave);
        usuarios.save(usuario);

        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"" + correo + "\",\"clave\":\"" + clave
                                + "\",\"rol\":\"CLIENTE\"}"))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
        org.junit.jupiter.api.Assertions.assertNotNull(session);
        mockMvc.perform(get("/cliente/index").session(session))
                .andExpect(status().isOk());
    }
}
