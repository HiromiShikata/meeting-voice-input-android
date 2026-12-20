pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "meeting-voice-input-android"
include(":app")
include(":fake-meeting"); project(":fake-meeting").projectDir = file("verification/fake-meeting")
