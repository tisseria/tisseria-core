package com.tisseria.iam.testutil.annotation

import com.tisseria.iam.IamApplication
import com.tisseria.iam.config.IntegrationTestAutoConfiguration
import kotlin.annotation.AnnotationRetention.RUNTIME
import kotlin.annotation.AnnotationTarget.CLASS
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc

@Target(CLASS)
@Retention(RUNTIME)
@SpringBootTest(classes = [IamApplication::class, IntegrationTestAutoConfiguration::class])
@AutoConfigureMockMvc
annotation class IntegrationTest