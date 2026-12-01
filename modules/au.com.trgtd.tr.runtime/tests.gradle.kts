description = "TR-Runtime"

plugins {
    id("java-library")
    id("au.com.trgtd.migration.antpathsourceset")
}

dependencies {
    implementation(libs.netbeans.api.openide.dialogs)
    implementation(libs.netbeans.api.openide.util)
    implementation(libs.netbeans.api.openide.util.ui)
}
