package com.example.data

enum class PisoEcologico(
    val displayName: String,
    val altitudeRange: String,
    val keyCrops: List<String>
) {
    ALTIPLANO(
        displayName = "Altiplano",
        altitudeRange = "3.600 – 4.200 m s.n.m.",
        keyCrops = listOf("Quinua", "Papa", "Haba", "Cebada", "Zanahoria")
    ),
    VALLE(
        displayName = "Valle / Yungas",
        altitudeRange = "1.400 – 3.000 m s.n.m.",
        keyCrops = listOf("Maíz", "Papa", "Hortalizas", "Frutales", "Café")
    ),
    LLANO_CHACO(
        displayName = "Llano / Chaco",
        altitudeRange = "150 – 850 m s.n.m.",
        keyCrops = listOf("Soya", "Arroz", "Maíz", "Caña", "Yuca")
    )
}

data class ProvinciaBolivia(
    val id: String,
    val nombre: String,
    val referenciaMunicipal: String,
    val departamentoId: String,
    val latitud: Double,
    val longitud: Double,
    val altitudMetros: Int,
    val pisoEcologico: PisoEcologico
)

data class DepartamentoBolivia(
    val id: String,
    val nombre: String,
    val provincias: List<ProvinciaBolivia>
)

object BoliviaLocations {

    const val DEFAULT_DEPARTMENT_ID = "la_paz"
    const val DEFAULT_PROVINCE_ID = "lp_aroma"

    val departamentos: List<DepartamentoBolivia> = listOf(
        DepartamentoBolivia(
            id = "la_paz",
            nombre = "La Paz",
            provincias = listOf(
                ProvinciaBolivia(
                    id = "lp_aroma",
                    nombre = "Aroma",
                    referenciaMunicipal = "Sica Sica · Patacamaya · Ayo Ayo · Umala",
                    departamentoId = "la_paz",
                    latitud = -17.258,
                    longitud = -67.921,
                    altitudMetros = 3850,
                    pisoEcologico = PisoEcologico.ALTIPLANO
                ),
                ProvinciaBolivia(
                    id = "lp_ingavi",
                    nombre = "Ingavi",
                    referenciaMunicipal = "Viacha · Guaqui · Tiahuanaco",
                    departamentoId = "la_paz",
                    latitud = -16.653,
                    longitud = -68.302,
                    altitudMetros = 3870,
                    pisoEcologico = PisoEcologico.ALTIPLANO
                ),
                ProvinciaBolivia(
                    id = "lp_omasuyos",
                    nombre = "Omasuyos",
                    referenciaMunicipal = "Achacachi · Ancoraimes",
                    departamentoId = "la_paz",
                    latitud = -16.046,
                    longitud = -68.685,
                    altitudMetros = 3854,
                    pisoEcologico = PisoEcologico.ALTIPLANO
                ),
                ProvinciaBolivia(
                    id = "lp_pacajes",
                    nombre = "Pacajes",
                    referenciaMunicipal = "Coro Coro · Caquiaviri",
                    departamentoId = "la_paz",
                    latitud = -17.175,
                    longitud = -68.449,
                    altitudMetros = 3980,
                    pisoEcologico = PisoEcologico.ALTIPLANO
                ),
                ProvinciaBolivia(
                    id = "lp_loayza",
                    nombre = "Loayza",
                    referenciaMunicipal = "Luribay · Sapahaqui",
                    departamentoId = "la_paz",
                    latitud = -17.064,
                    longitud = -67.661,
                    altitudMetros = 2560,
                    pisoEcologico = PisoEcologico.VALLE
                ),
                ProvinciaBolivia(
                    id = "lp_nor_yungas",
                    nombre = "Nor Yungas",
                    referenciaMunicipal = "Coroico · Coripata",
                    departamentoId = "la_paz",
                    latitud = -16.189,
                    longitud = -67.727,
                    altitudMetros = 1750,
                    pisoEcologico = PisoEcologico.VALLE
                ),
                ProvinciaBolivia(
                    id = "lp_iturralde",
                    nombre = "Abel Iturralde",
                    referenciaMunicipal = "Ixiamas · San Buenaventura",
                    departamentoId = "la_paz",
                    latitud = -13.767,
                    longitud = -68.133,
                    altitudMetros = 280,
                    pisoEcologico = PisoEcologico.LLANO_CHACO
                )
            )
        ),
        DepartamentoBolivia(
            id = "cochabamba",
            nombre = "Cochabamba",
            provincias = listOf(
                ProvinciaBolivia(
                    id = "cb_quillacollo",
                    nombre = "Quillacollo",
                    referenciaMunicipal = "Quillacollo · Tiquipaya · Sipe Sipe",
                    departamentoId = "cochabamba",
                    latitud = -17.392,
                    longitud = -66.278,
                    altitudMetros = 2560,
                    pisoEcologico = PisoEcologico.VALLE
                ),
                ProvinciaBolivia(
                    id = "cb_punata",
                    nombre = "Punata",
                    referenciaMunicipal = "Punata · Cliza · Villa Rivero",
                    departamentoId = "cochabamba",
                    latitud = -17.542,
                    longitud = -65.834,
                    altitudMetros = 2720,
                    pisoEcologico = PisoEcologico.VALLE
                ),
                ProvinciaBolivia(
                    id = "cb_chapare",
                    nombre = "Chapare",
                    referenciaMunicipal = "Villa Tunari · Sacaba · Colomi",
                    departamentoId = "cochabamba",
                    latitud = -16.974,
                    longitud = -65.420,
                    altitudMetros = 310,
                    pisoEcologico = PisoEcologico.LLANO_CHACO
                ),
                ProvinciaBolivia(
                    id = "cb_campero",
                    nombre = "Narciso Campero",
                    referenciaMunicipal = "Aiquile · Omereque · Pasorapa",
                    departamentoId = "cochabamba",
                    latitud = -18.204,
                    longitud = -65.181,
                    altitudMetros = 2250,
                    pisoEcologico = PisoEcologico.VALLE
                ),
                ProvinciaBolivia(
                    id = "cb_tapacari",
                    nombre = "Tapacarí",
                    referenciaMunicipal = "Tapacarí · Challa",
                    departamentoId = "cochabamba",
                    latitud = -17.512,
                    longitud = -66.615,
                    altitudMetros = 3680,
                    pisoEcologico = PisoEcologico.ALTIPLANO
                )
            )
        ),
        DepartamentoBolivia(
            id = "santa_cruz",
            nombre = "Santa Cruz",
            provincias = listOf(
                ProvinciaBolivia(
                    id = "sc_santistevan",
                    nombre = "Obispo Santistevan",
                    referenciaMunicipal = "Montero · Saavedra · Mineros",
                    departamentoId = "santa_cruz",
                    latitud = -17.339,
                    longitud = -63.250,
                    altitudMetros = 300,
                    pisoEcologico = PisoEcologico.LLANO_CHACO
                ),
                ProvinciaBolivia(
                    id = "sc_andres_ibanez",
                    nombre = "Andrés Ibáñez",
                    referenciaMunicipal = "Santa Cruz · Cotoca · El Torno",
                    departamentoId = "santa_cruz",
                    latitud = -17.783,
                    longitud = -63.182,
                    altitudMetros = 416,
                    pisoEcologico = PisoEcologico.LLANO_CHACO
                ),
                ProvinciaBolivia(
                    id = "sc_ichilo",
                    nombre = "Ichilo",
                    referenciaMunicipal = "Yapacaní · Buena Vista · San Carlos",
                    departamentoId = "santa_cruz",
                    latitud = -17.403,
                    longitud = -63.884,
                    altitudMetros = 320,
                    pisoEcologico = PisoEcologico.LLANO_CHACO
                ),
                ProvinciaBolivia(
                    id = "sc_vallegrande",
                    nombre = "Vallegrande",
                    referenciaMunicipal = "Vallegrande · Trigal · Moro Moro",
                    departamentoId = "santa_cruz",
                    latitud = -18.489,
                    longitud = -64.106,
                    altitudMetros = 2030,
                    pisoEcologico = PisoEcologico.VALLE
                ),
                ProvinciaBolivia(
                    id = "sc_chiquitos",
                    nombre = "Chiquitos",
                    referenciaMunicipal = "San José · Pailón · Roboré",
                    departamentoId = "santa_cruz",
                    latitud = -17.845,
                    longitud = -60.742,
                    altitudMetros = 290,
                    pisoEcologico = PisoEcologico.LLANO_CHACO
                ),
                ProvinciaBolivia(
                    id = "sc_cordillera",
                    nombre = "Cordillera",
                    referenciaMunicipal = "Camiri · Charagua · Cabezas",
                    departamentoId = "santa_cruz",
                    latitud = -20.038,
                    longitud = -63.518,
                    altitudMetros = 810,
                    pisoEcologico = PisoEcologico.LLANO_CHACO
                )
            )
        ),
        DepartamentoBolivia(
            id = "oruro",
            nombre = "Oruro",
            provincias = listOf(
                ProvinciaBolivia(
                    id = "or_cercado",
                    nombre = "Cercado",
                    referenciaMunicipal = "Oruro · Caracollo · Soracachi",
                    departamentoId = "oruro",
                    latitud = -17.964,
                    longitud = -67.106,
                    altitudMetros = 3735,
                    pisoEcologico = PisoEcologico.ALTIPLANO
                ),
                ProvinciaBolivia(
                    id = "or_avaroa",
                    nombre = "Eduardo Avaroa",
                    referenciaMunicipal = "Challapata · Santuario de Quillacas",
                    departamentoId = "oruro",
                    latitud = -18.902,
                    longitud = -66.770,
                    altitudMetros = 3718,
                    pisoEcologico = PisoEcologico.ALTIPLANO
                ),
                ProvinciaBolivia(
                    id = "or_cabrera",
                    nombre = "Ladislao Cabrera",
                    referenciaMunicipal = "Salinas de Garci Mendoza · Pampa Aullagas",
                    departamentoId = "oruro",
                    latitud = -19.636,
                    longitud = -67.674,
                    altitudMetros = 3732,
                    pisoEcologico = PisoEcologico.ALTIPLANO
                ),
                ProvinciaBolivia(
                    id = "or_sajama",
                    nombre = "Sajama",
                    referenciaMunicipal = "Curahuara de Carangas · Turco",
                    departamentoId = "oruro",
                    latitud = -17.868,
                    longitud = -68.404,
                    altitudMetros = 3900,
                    pisoEcologico = PisoEcologico.ALTIPLANO
                )
            )
        ),
        DepartamentoBolivia(
            id = "potosi",
            nombre = "Potosí",
            provincias = listOf(
                ProvinciaBolivia(
                    id = "pt_tomas_frias",
                    nombre = "Tomás Frías",
                    referenciaMunicipal = "Potosí · Tinguipaya · Yocalla",
                    departamentoId = "potosi",
                    latitud = -19.583,
                    longitud = -65.753,
                    altitudMetros = 3900,
                    pisoEcologico = PisoEcologico.ALTIPLANO
                ),
                ProvinciaBolivia(
                    id = "pt_quijarro",
                    nombre = "Antonio Quijarro",
                    referenciaMunicipal = "Uyuni · Tomave · Porco",
                    departamentoId = "potosi",
                    latitud = -20.460,
                    longitud = -66.825,
                    altitudMetros = 3670,
                    pisoEcologico = PisoEcologico.ALTIPLANO
                ),
                ProvinciaBolivia(
                    id = "pt_chayanta",
                    nombre = "Chayanta",
                    referenciaMunicipal = "Colquechaca · Ravelo · Ocurí",
                    departamentoId = "potosi",
                    latitud = -18.700,
                    longitud = -66.004,
                    altitudMetros = 3750,
                    pisoEcologico = PisoEcologico.ALTIPLANO
                ),
                ProvinciaBolivia(
                    id = "pt_nor_chichas",
                    nombre = "Nor Chichas",
                    referenciaMunicipal = "Cotagaita · Vitichi",
                    departamentoId = "potosi",
                    latitud = -20.818,
                    longitud = -65.657,
                    altitudMetros = 2620,
                    pisoEcologico = PisoEcologico.VALLE
                ),
                ProvinciaBolivia(
                    id = "pt_sud_lipez",
                    nombre = "Sud Lípez",
                    referenciaMunicipal = "San Pablo de Lípez · Mojinete",
                    departamentoId = "potosi",
                    latitud = -21.682,
                    longitud = -66.625,
                    altitudMetros = 4200,
                    pisoEcologico = PisoEcologico.ALTIPLANO
                )
            )
        ),
        DepartamentoBolivia(
            id = "chuquisaca",
            nombre = "Chuquisaca",
            provincias = listOf(
                ProvinciaBolivia(
                    id = "ch_oropeza",
                    nombre = "Oropeza",
                    referenciaMunicipal = "Sucre · Yotala · Poroma",
                    departamentoId = "chuquisaca",
                    latitud = -19.019,
                    longitud = -65.262,
                    altitudMetros = 2790,
                    pisoEcologico = PisoEcologico.VALLE
                ),
                ProvinciaBolivia(
                    id = "ch_nor_cinti",
                    nombre = "Nor Cinti",
                    referenciaMunicipal = "Camargo · San Lucas · Incahuasi",
                    departamentoId = "chuquisaca",
                    latitud = -20.640,
                    longitud = -65.209,
                    altitudMetros = 2406,
                    pisoEcologico = PisoEcologico.VALLE
                ),
                ProvinciaBolivia(
                    id = "ch_tomina",
                    nombre = "Tomina",
                    referenciaMunicipal = "Padilla · Sopachuy · Villa Alcalá",
                    departamentoId = "chuquisaca",
                    latitud = -19.308,
                    longitud = -64.303,
                    altitudMetros = 2100,
                    pisoEcologico = PisoEcologico.VALLE
                ),
                ProvinciaBolivia(
                    id = "ch_luis_calvo",
                    nombre = "Luis Calvo",
                    referenciaMunicipal = "Muyupampa · Huacaya · Macharetí",
                    departamentoId = "chuquisaca",
                    latitud = -19.894,
                    longitud = -63.752,
                    altitudMetros = 850,
                    pisoEcologico = PisoEcologico.LLANO_CHACO
                )
            )
        ),
        DepartamentoBolivia(
            id = "tarija",
            nombre = "Tarija",
            provincias = listOf(
                ProvinciaBolivia(
                    id = "tj_cercado",
                    nombre = "Cercado",
                    referenciaMunicipal = "Tarija · Valle de la Concepción",
                    departamentoId = "tarija",
                    latitud = -21.535,
                    longitud = -64.729,
                    altitudMetros = 1854,
                    pisoEcologico = PisoEcologico.VALLE
                ),
                ProvinciaBolivia(
                    id = "tj_aviles",
                    nombre = "José María Avilés",
                    referenciaMunicipal = "Uriondo · Yunchará",
                    departamentoId = "tarija",
                    latitud = -21.696,
                    longitud = -64.656,
                    altitudMetros = 1715,
                    pisoEcologico = PisoEcologico.VALLE
                ),
                ProvinciaBolivia(
                    id = "tj_arce",
                    nombre = "Aniceto Arce",
                    referenciaMunicipal = "Padcaya · Bermejo",
                    departamentoId = "tarija",
                    latitud = -22.732,
                    longitud = -64.337,
                    altitudMetros = 420,
                    pisoEcologico = PisoEcologico.LLANO_CHACO
                ),
                ProvinciaBolivia(
                    id = "tj_gran_chaco",
                    nombre = "Gran Chaco",
                    referenciaMunicipal = "Yacuiba · Villamontes · Caraparí",
                    departamentoId = "tarija",
                    latitud = -22.016,
                    longitud = -63.677,
                    altitudMetros = 620,
                    pisoEcologico = PisoEcologico.LLANO_CHACO
                )
            )
        ),
        DepartamentoBolivia(
            id = "beni",
            nombre = "Beni",
            provincias = listOf(
                ProvinciaBolivia(
                    id = "bn_cercado",
                    nombre = "Cercado",
                    referenciaMunicipal = "Trinidad · San Javier",
                    departamentoId = "beni",
                    latitud = -14.833,
                    longitud = -64.900,
                    altitudMetros = 155,
                    pisoEcologico = PisoEcologico.LLANO_CHACO
                ),
                ProvinciaBolivia(
                    id = "bn_ballivian",
                    nombre = "José Ballivián",
                    referenciaMunicipal = "Reyes · San Borja · Rurrenabaque",
                    departamentoId = "beni",
                    latitud = -14.296,
                    longitud = -67.335,
                    altitudMetros = 200,
                    pisoEcologico = PisoEcologico.LLANO_CHACO
                ),
                ProvinciaBolivia(
                    id = "bn_vaca_diez",
                    nombre = "Vaca Díez",
                    referenciaMunicipal = "Riberalta · Guayaramerín",
                    departamentoId = "beni",
                    latitud = -11.006,
                    longitud = -66.063,
                    altitudMetros = 135,
                    pisoEcologico = PisoEcologico.LLANO_CHACO
                ),
                ProvinciaBolivia(
                    id = "bn_moxos",
                    nombre = "Moxos",
                    referenciaMunicipal = "San Ignacio de Moxos",
                    departamentoId = "beni",
                    latitud = -14.996,
                    longitud = -65.640,
                    altitudMetros = 160,
                    pisoEcologico = PisoEcologico.LLANO_CHACO
                )
            )
        ),
        DepartamentoBolivia(
            id = "pando",
            nombre = "Pando",
            provincias = listOf(
                ProvinciaBolivia(
                    id = "pd_nicolas_suarez",
                    nombre = "Nicolás Suárez",
                    referenciaMunicipal = "Cobija · Porvenir · Bella Flor",
                    departamentoId = "pando",
                    latitud = -11.026,
                    longitud = -68.769,
                    altitudMetros = 235,
                    pisoEcologico = PisoEcologico.LLANO_CHACO
                ),
                ProvinciaBolivia(
                    id = "pd_manuripi",
                    nombre = "Manuripi",
                    referenciaMunicipal = "Puerto Rico · Filadelfia",
                    departamentoId = "pando",
                    latitud = -11.103,
                    longitud = -67.552,
                    altitudMetros = 185,
                    pisoEcologico = PisoEcologico.LLANO_CHACO
                ),
                ProvinciaBolivia(
                    id = "pd_madre_de_dios",
                    nombre = "Madre de Dios",
                    referenciaMunicipal = "Puerto Gonzalo Moreno · Sena",
                    departamentoId = "pando",
                    latitud = -11.083,
                    longitud = -66.167,
                    altitudMetros = 150,
                    pisoEcologico = PisoEcologico.LLANO_CHACO
                )
            )
        )
    )

    val defaultDepartamento: DepartamentoBolivia
        get() = departamentos.first { it.id == DEFAULT_DEPARTMENT_ID }

    val defaultProvincia: ProvinciaBolivia
        get() = defaultDepartamento.provincias.first { it.id == DEFAULT_PROVINCE_ID }

    fun findDepartamento(departamentoId: String?): DepartamentoBolivia {
        return departamentos.firstOrNull { it.id == departamentoId } ?: defaultDepartamento
    }

    fun findProvincia(provinciaId: String?): ProvinciaBolivia {
        for (dep in departamentos) {
            dep.provincias.firstOrNull { it.id == provinciaId }?.let { return it }
        }
        return defaultProvincia
    }

    fun findDepartamentoByProvincia(provinciaId: String?): DepartamentoBolivia {
        for (dep in departamentos) {
            if (dep.provincias.any { it.id == provinciaId }) return dep
        }
        return defaultDepartamento
    }
}
