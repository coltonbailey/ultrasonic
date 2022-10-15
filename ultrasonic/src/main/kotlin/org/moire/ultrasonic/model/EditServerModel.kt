/*
 * EditServerModel.kt
 * Copyright (C) 2009-2022 Ultrasonic developers
 *
 * Distributed under terms of the GNU GPLv3 license.
 */

package org.moire.ultrasonic.model

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import org.moire.ultrasonic.BuildConfig
import org.moire.ultrasonic.R
import org.moire.ultrasonic.api.subsonic.SubsonicAPIClient
import org.moire.ultrasonic.api.subsonic.SubsonicAPIVersions
import org.moire.ultrasonic.api.subsonic.SubsonicClientConfiguration
import org.moire.ultrasonic.api.subsonic.SubsonicRESTException
import org.moire.ultrasonic.api.subsonic.falseOnFailure
import org.moire.ultrasonic.api.subsonic.response.ChatMessagesResponse
import org.moire.ultrasonic.api.subsonic.response.SubsonicResponse
import org.moire.ultrasonic.api.subsonic.throwOnFailure
import org.moire.ultrasonic.data.ServerSetting
import org.moire.ultrasonic.service.MusicServiceFactory
import org.moire.ultrasonic.util.Constants
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import timber.log.Timber
import java.io.IOException

class EditServerModel(val app: Application): AndroidViewModel(app) {

    private fun isServerFunctionAvailable(
        type: Feature,
        function: () -> Response<out SubsonicResponse>
    ): FeatureSupport {
        val result = try {
            function().falseOnFailure()
        } catch (_: IOException) {
            false
        } catch (_: SubsonicRESTException) {
            false
        }
        return FeatureSupport(type, result)
    }

    private fun isServerFunctionAvailable2(
        type: Feature,
        response: SubsonicResponse
    ): FeatureSupport {
        val result = try {
            response.falseOnFailure()
        } catch (_: IOException) {
            false
        } catch (_: SubsonicRESTException) {
            false
        }
        return FeatureSupport(type, result)
    }
    /**
     * This extension checks API call results for errors, API version, etc
     * @return Boolean: True if everything was ok, false if an error was found
     */
    fun SubsonicResponse.falseOnFailure(): Boolean {
        return (this.status === SubsonicResponse.Status.OK)
    }



    private fun requestFlow(i: Int, subsonicApiClient: SubsonicAPIClient): Flow<FeatureSupport> = flow {
        when(i) {
            0 -> {
                val chat = subsonicApiClient.api.getChatMessagesSuspend()
                emit(isServerFunctionAvailable2(Feature.CHAT, chat))
            }
            1 -> emit(isServerFunctionAvailable(Feature.BOOKMARK) {
                subsonicApiClient.api.getChatMessages().execute()
            })
            2 -> emit(isServerFunctionAvailable(Feature.SHARE) {
                    subsonicApiClient.api.getShares().execute()
                })
            3 -> emit(isServerFunctionAvailable(Feature.PODCAST) {
                subsonicApiClient.api.getPodcasts().execute()
            })
            4 -> emit(isServerFunctionAvailable(Feature.JUKEBOX) {
                //val username = activeServerProvider.getActiveServer().userName
                val response = subsonicApiClient.api.getUser("muk").execute()
                if (!response.body()!!.user.jukeboxRole) throw java.lang.UnsupportedOperationException()
                response
            })
        }
    }

    @OptIn(FlowPreview::class)
    fun getFlatFlow(currentServerSetting: ServerSetting): Flow<FeatureSupport>  {
        println("Flow started")

        val subsonicApiClient = buildTestClient(currentServerSetting)

        // Execute a ping to retrieve the API version.
        // This is accepted to fail if the authentication is incorrect yet.
        var pingResponse = subsonicApiClient.api.ping().execute()
        if (pingResponse.body() != null) {
            val restApiVersion = pingResponse.body()!!.version.restApiVersion
            currentServerSetting.minimumApiVersion = restApiVersion
            Timber.i("Server minimum API version set to %s", restApiVersion)
        }

        // Execute a ping to check the authentication, now using the correct API version.
        pingResponse = subsonicApiClient.api.ping().execute()
        pingResponse.throwOnFailure()


        return (0..3).asFlow().flatMapMerge { requestFlow(it, subsonicApiClient) }

    }

    fun queryFeatureSupport(currentServerSetting: ServerSetting): Flow<FeatureSupport> = flow {




//        val licenseResponse = subsonicApiClient.api.getLicense().execute()
//        licenseResponse.throwOnFailure()
//
//        if (!licenseResponse.body()!!.license.valid) {
//            return getProgress() + "\n" +
//                    resources.getString(R.string.settings_testing_unlicensed)
//        }
//        return getProgress()

    }

    private fun buildTestClient(serverSetting: ServerSetting): SubsonicAPIClient {
        val configuration = SubsonicClientConfiguration(
            serverSetting.url,
            serverSetting.userName,
            serverSetting.password,
            SubsonicAPIVersions.getClosestKnownClientApiVersion(
                Constants.REST_PROTOCOL_VERSION
            ),
            Constants.REST_CLIENT_ID,
            serverSetting.allowSelfSignedCertificate,
            serverSetting.forcePlainTextPassword,
            BuildConfig.DEBUG
        )
        return SubsonicAPIClient(configuration)
    }

    companion object {
        enum class Feature(val named: String) {
            CHAT("chat"),
            BOOKMARK("bookmark"),
            SHARE("share"),
            PODCAST("podcast"),
            JUKEBOX("jukebox")
        }
        data class FeatureSupport(val type: Feature, val supported: Boolean)
    }
}
