description = "Lógica pura do Rixs Client: módulos, eventos, config e UI. Não importa nada de net.minecraft."

dependencies {
    "api"(project(":render-api"))
    // A 1.8.9 já traz o Gson 2.2.4; usamos a mesma versão sem empacotar.
    "compileOnly"("com.google.code.gson:gson:2.2.4")
    "testImplementation"("com.google.code.gson:gson:2.2.4")
}
