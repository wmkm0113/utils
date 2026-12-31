package org.nervousync.test.net;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.nervousync.beans.request.RequestInfo;
import org.nervousync.enumerations.web.HttpMethodOption;
import org.nervousync.test.BaseTest;
import org.nervousync.utils.commons.StringUtils;
import org.nervousync.utils.net.RequestUtils;

import java.net.http.HttpResponse;
import java.security.cert.CertificateEncodingException;
import java.util.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class RequestTest extends BaseTest {

	@Test
	@Order(0)
	public void httpMethod() {
		this.logger.info("Request_HTTP_Method", RequestUtils.httpMethodOption("get"));
		this.logger.info("Request_HTTP_Method", RequestUtils.httpMethodOption("post"));
		this.logger.info("Request_HTTP_Method", RequestUtils.httpMethodOption("put"));
		this.logger.info("Request_HTTP_Method", RequestUtils.httpMethodOption("trace"));
		this.logger.info("Request_HTTP_Method", RequestUtils.httpMethodOption("head"));
		this.logger.info("Request_HTTP_Method", RequestUtils.httpMethodOption("delete"));
		this.logger.info("Request_HTTP_Method", RequestUtils.httpMethodOption("options"));
	}

	@Test
	@Order(10)
	public void DNS() {
		this.logger.info("Request_Resolve_Domain", "www.baidu.com", RequestUtils.resolveDomain("www.baidu.com"));
	}

	@Test
	@Order(20)
	public void SSL() {
		Optional.ofNullable(RequestUtils.serverCertificate("https://www.baidu.com"))
				.ifPresent(certificate -> {
					try {
						this.logger.info("Request_Read_Certificate", "https://www.baidu.com", StringUtils.base64Encode(certificate.getEncoded()));
					} catch (CertificateEncodingException e) {
						throw new RuntimeException(e);
					}
				});
	}

	@Test
	@Order(25)
	public void matrixParameters() {
		HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
		Mockito.when(request.getRequestURI()).thenReturn("/request/path;param1=value1;param1=value2;param2=value3;param2=value4;param2=value5");
		String parameters = ";param1=value1;param1=value2;param2=value3;param2=value4;param2=value5";
		List<Map<String, String[]>> parametersList = RequestUtils.parseMatrixParameters(request);
		assertEquals(1, parametersList.size());
		Map<String, String[]> matrixParameters = parametersList.get(0);
		assertEquals(2, matrixParameters.size());
		assertTrue(matrixParameters.containsKey("param1"));
		assertEquals(2, matrixParameters.get("param1").length);
		assertTrue(matrixParameters.containsKey("param2"));
		assertEquals(3, matrixParameters.get("param2").length);
		assertEquals(parameters, RequestUtils.createMatrixString(matrixParameters).toString());
	}

	@Test
	@Order(30)
	public void contentLength() {
		this.logger.info("Request_Content_Length", RequestUtils.contentLength("http://www.baidu.com"));
	}

	@Test
	@Order(40)
	public void sendRequest() {
		RequestInfo requestInfo = RequestInfo.builder(HttpMethodOption.GET).requestUrl("http://www.baidu.com").acceptType("gzip").build();
		Optional.ofNullable(RequestUtils.sendRequest(requestInfo, String.class))
				.ifPresent(responseData ->
						this.logger.info("Request_Content_Info", responseData.length(), responseData));
	}

	@Test
	@Order(50)
	public void sendAsyncRequest() throws Exception {
		RequestInfo requestInfo = RequestInfo.builder(HttpMethodOption.GET).requestUrl("http://www.baidu.com").acceptType("gzip").build();
		String responseData = RequestUtils.sendAsyncRequest(requestInfo, HttpResponse.BodyHandlers.ofString()).get().body();
		this.logger.info("Request_Content_Info", responseData.length(), responseData);
	}
}
