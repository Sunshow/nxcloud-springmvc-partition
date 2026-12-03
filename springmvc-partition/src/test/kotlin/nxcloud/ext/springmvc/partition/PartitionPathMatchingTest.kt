package nxcloud.ext.springmvc.partition

import jakarta.servlet.RequestDispatcher
import nxcloud.ext.springmvc.partition.context.PartitionRequestContextHolder
import nxcloud.ext.springmvc.partition.controller.PartitionErrorController
import nxcloud.ext.springmvc.partition.exception.PartitionServletWrapperException
import nxcloud.ext.springmvc.partition.spi.MvcPartitionRegistration
import nxcloud.ext.springmvc.partition.spi.PartitionRequestContext
import nxcloud.ext.springmvc.partition.util.PartitionPathMatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.ui.ExtendedModelMap
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes

class PartitionPathMatchingTest {

    class TestProtocolRequestContext : PartitionRequestContext

    class TestProtocolServletWrapperException(
        statusCode: Int,
        requestUri: String?,
        message: String?,
        cause: Throwable?,
    ) : PartitionServletWrapperException(
        statusCode = statusCode,
        partition = "protocol",
        requestUri = requestUri,
        message = message,
        cause = cause,
    )

    @Configuration
    open class TestConfig {
        @Bean
        open fun holder() = PartitionRequestContextHolder()

        @Bean
        open fun errorController() = PartitionErrorController()

        @Bean
        open fun protocolPartition() = MvcPartitionRegistration(
            "protocol",
            TestProtocolRequestContext::class.java,
            TestProtocolServletWrapperException::class.java,
        )
    }

    @AfterEach
    fun tearDown() {
        PartitionRequestContextHolder.reset()
        RequestContextHolder.resetRequestAttributes()
    }

    @Test
    fun `normalizes bare prefix, double slashes, and path parameters`() {
        assertEquals("/protocol", PartitionPathMatcher.resolveMappingUri("/api/protocol", "/api"))
        assertEquals("/protocol/", PartitionPathMatcher.resolveMappingUri("/api/protocol/", "/api"))
        assertEquals("/protocol/v1/models", PartitionPathMatcher.resolveMappingUri("/api//protocol///v1/models", "/api"))
        assertEquals("/protocol/models", PartitionPathMatcher.resolveMappingUri("/api;jsessionid=1/protocol/models", "/api"))

        assertTrue(PartitionPathMatcher.matchesPartition("/protocol", "protocol"))
        assertTrue(PartitionPathMatcher.matchesPartition("/protocol/", "protocol"))
        assertTrue(PartitionPathMatcher.matchesPartition("/protocol/openai/v1", "protocol"))
        assertFalse(PartitionPathMatcher.matchesPartition("/protocol2", "protocol"))
        assertFalse(PartitionPathMatcher.matchesPartition("/proto", "protocol"))
    }

    @Test
    fun `holder and error controller resolve bare partition root without ClassCastException`() {
        AnnotationConfigApplicationContext(TestConfig::class.java).use { ctx ->
            val request = MockHttpServletRequest("GET", "/api/protocol").apply {
                contextPath = "/api"
            }
            val response = MockHttpServletResponse()
            RequestContextHolder.setRequestAttributes(ServletRequestAttributes(request, response))
            PartitionRequestContextHolder.reset()

            val currentContext = PartitionRequestContextHolder.current()
            assertTrue(currentContext is TestProtocolRequestContext)

            val errorController = ctx.getBean(PartitionErrorController::class.java)
            val errorRequest = MockHttpServletRequest("GET", "/api/error").apply {
                contextPath = "/api"
                setAttribute(RequestDispatcher.ERROR_STATUS_CODE, 404)
                setAttribute(RequestDispatcher.FORWARD_REQUEST_URI, "/api/protocol")
                setAttribute(RequestDispatcher.ERROR_MESSAGE, "Not Found")
            }
            val thrown = assertThrows(TestProtocolServletWrapperException::class.java) {
                errorController.handleError(errorRequest, ExtendedModelMap())
            }
            assertEquals(404, thrown.statusCode)
            assertEquals("protocol", thrown.partition)
        }
    }

}
