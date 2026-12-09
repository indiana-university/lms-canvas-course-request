package edu.iu.uits.lms.siterequest;

/*-
 * #%L
 * siterequest
 * %%
 * Copyright (C) 2015 - 2025 Indiana University
 * %%
 * Redistribution and use in source and binary forms, with or without modification,
 * are permitted provided that the following conditions are met:
 * 
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 * 
 * 3. Neither the name of the Indiana University nor the names of its contributors
 *    may be used to endorse or promote products derived from this software without
 *    specific prior written permission.
 * 
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE DISCLAIMED.
 * IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT,
 * INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING,
 * BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE,
 * DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE
 * OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED
 * OF THE POSSIBILITY OF SUCH DAMAGE.
 * #L%
 */

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.metrics.buffering.BufferingApplicationStartup;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import uk.ac.ox.ctl.lti13.ags.DeepLinkService;
import uk.ac.ox.ctl.lti13.ags.LineItemService;
import uk.ac.ox.ctl.lti13.ags.ResultService;
import uk.ac.ox.ctl.lti13.ags.ScoreService;
import uk.ac.ox.ctl.lti13.nrps.NamesRoleService;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * As of springdoc-openapi 3.0.0-3.1.0, hitting /api/v3/api-docs on a tool with
 * @RepositoryRestResource repos can throw a NullPointerException in
 * SpringDocDataRestUtils and 500 the whole swagger doc.
 * See springdoc/springdoc-openapi#3337, #3328.
 *
 * Checked against this tool on springdoc-openapi 3.2.1: the NPE does not reproduce, so no
 * JpaRestConfig workaround is applied. This test guards that /api/v3/api-docs keeps returning
 * 200 with both the hand-written REST endpoints and the Spring Data REST (@RepositoryRestResource)
 * paths documented. If a future springdoc version regresses, this test fails with the 500.
 */
@SpringBootTest(classes = {WebApplication.class},
        properties = {"oauth.tokenprovider.url=http://foo", "lms.rabbitmq.queue_env_suffix=CI",
                "canvas.host=asdf", "lti.errorcontact.name=asdf", "lti.errorcontact.link=asdf",
                "spring.rabbitmq.listener.simple.auto-startup=false", "lms.swagger.cors.origin=123",
                "lms.db.poolType=", "canvas.token=1234", "catalog.token=1234"})
@AutoConfigureMockMvc
@ActiveProfiles({"swagger"})
@AutoConfigureTestDatabase
public class ApiDocsTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private NamesRoleService namesRoleService;

    // As of lms-embedded-services 7.1.x, LtiClientConfig eagerly builds real LineItemService/ScoreService/
    // ResultService/DeepLinkService beans that call Lti13Service.getJKS(), which needs a real signing keypair
    // from the LTI_KEY_PAIRS table - not present in the test H2 database. Mock them out so context load
    // doesn't try to construct the real ones.
    @MockitoBean
    private LineItemService lineItemService;

    @MockitoBean
    private ScoreService scoreService;

    @MockitoBean
    private ResultService resultService;

    @MockitoBean
    private DeepLinkService deepLinkService;

    @MockitoBean
    private BufferingApplicationStartup bufferingApplicationStartup;

    @Test
    public void apiDocsReturnsOk() throws Exception {
        mvc.perform(get("/api/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.openapi").exists())
                // This tool's own hand-written REST endpoints, to confirm the doc is fully populated
                .andExpect(jsonPath("$.paths['/rest/props/all']").exists())
                .andExpect(jsonPath("$.paths['/rest/site-request-hidden-account/{name}/createbyname']").exists())
                // One line per @RepositoryRestResource-backed path. Add a new line
                // whenever a new such repository is added to this tool.
                .andExpect(jsonPath("$.paths['/site-request-hidden-account']").exists());
    }
}
