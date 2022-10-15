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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.moire.ultrasonic.BuildConfig
import org.moire.ultrasonic.api.subsonic.SubsonicAPIClient
import org.moire.ultrasonic.api.subsonic.SubsonicAPIVersions
import org.moire.ultrasonic.api.subsonic.SubsonicClientConfiguration
import org.moire.ultrasonic.api.subsonic.SubsonicRESTException
import org.moire.ultrasonic.api.subsonic.response.SubsonicResponse
import org.moire.ultrasonic.api.subsonic.throwOnFailure
import org.moire.ultrasonic.data.ActiveServerProvider
import org.moire.ultrasonic.data.ServerSetting
import org.moire.ultrasonic.util.Constants
import retrofit2.HttpException
import timber.log.Timber
import java.io.IOException

class EditServerModel(val app: Application) : AndroidViewModel(app), KoinComponent {

    val activeServerProvider: ActiveServerProvider by inject()


    private suspend fun serverFunctionAvailable(
        type: Feature,
        function: suspend () -> SubsonicResponse
    ): FeatureSupport {
        val result = try {
            function().falseOnFailure()
        } catch (_: IOException) {
            false
        } catch (_: SubsonicRESTException) {
            false
        } catch (_: HttpException) {
            false
        }
        return FeatureSupport(type, result)
    }

    /**
     * This extension checks API call results for errors, API version, etc
     * @return Boolean: True if everything was ok, false if an error was found
     */
    private fun SubsonicResponse.falseOnFailure(): Boolean {
        return (this.status === SubsonicResponse.Status.OK)
    }


    private fun requestFlow(i: Int, subsonicApiClient: SubsonicAPIClient): Flow<FeatureSupport> =
        flow {
            val api = subsonicApiClient.api

            when (i) {
                0 -> emit(
                    serverFunctionAvailable(Feature.CHAT, api::getChatMessagesSuspend)
                )
                1 -> emit(
                    serverFunctionAvailable(Feature.BOOKMARK, api::getBookmarksSuspend)
                )
                2 -> emit(
                    serverFunctionAvailable(Feature.SHARE, api::getSharesSuspend)
                )
                3 -> emit(
                    serverFunctionAvailable(Feature.PODCAST, api::getPodcastsSuspend)
                )
                4 -> {
                    emit(
                        serverFunctionAvailable(Feature.JUKEBOX) {
                            val username = activeServerProvider.getActiveServer().userName
                            val user = subsonicApiClient.api.getUserSuspend(username)
                            if (user.jukeboxRole) throw java.lang.UnsupportedOperationException()
                            response
                        })
                }
            }
        }

    @OptIn(FlowPreview::class)
    fun getFlatFlow(currentServerSetting: ServerSetting): Flow<FeatureSupport> {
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


        return (0..4).asFlow().flatMapMerge { requestFlow(it, subsonicApiClient) }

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
