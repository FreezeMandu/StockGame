plugins {
    id("java")
    application
}

group = "org.example"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

dependencies {
    implementation("org.xerial:sqlite-jdbc:3.46.1.0")
    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType(JavaCompile::class) {
    options.encoding = "UTF-8"
}

tasks.test {
    useJUnitPlatform()
}

// 실행 진입점: Main 패키지의 Main 클래스 (src/main/java/Main/Main.java)
application {
    mainClass.set("Main.Main")
}

// 어느 IDE에서 실행해도 프로젝트 루트를 작업 디렉터리로 고정
tasks.named<JavaExec>("run") {
    workingDir = rootProject.projectDir
}
