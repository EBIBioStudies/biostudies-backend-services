package uk.ac.ebi.biostd.pmc.config

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import okhttp3.logging.HttpLoggingInterceptor.Level.BASIC
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import retrofit2.Retrofit
import uk.ac.ebi.biostd.pmc.client.PmcApi
import uk.ac.ebi.biostd.scheduler.properties.PmcImporterProperties
import java.util.concurrent.TimeUnit

@Configuration
class WebConfig {
    @Bean
    fun pmcApi(properties: PmcImporterProperties): PmcApi {
        return Retrofit.Builder()
            .baseUrl(properties.pmcBaseUrl)
            .client(httpClient())
            .build()
            .create(PmcApi::class.java)
    }

    private fun httpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor(HttpLoggingInterceptor().setLevel(BASIC))
            .readTimeout(1, TimeUnit.MINUTES)
            .writeTimeout(1, TimeUnit.MINUTES)
            .build()
    }
}
