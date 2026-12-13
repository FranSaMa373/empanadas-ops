package com.sanmartin.empanadas_backend.demo;

import java.time.LocalTime;
import java.util.List;

/**
 * The fictitious shop the demo shows: supplies, wholesalers, recipes, prices, fixed costs and opening hours.
 * Every name, price and amount is made up. Prices are today's; the history derives older ones from them.
 */
final class CatalogoDemo {

    private CatalogoDemo() { }

    /** Made-up wholesalers (never a real chain). */
    static final List<String> MAYORISTAS = List.of(
            "Mayorista Los Andes", "Carnes Don Rufino", "Lácteos La Pradera", "Verdulería El Quinchito");
    static final int ANDES = 0;
    static final int RUFINO = 1;
    static final int PRADERA = 2;
    static final int QUINCHITO = 3;

    /** The unit a supply is stored in, and how many of them one purchase unit (kg, l, u) has. */
    enum Unidad {
        GRAMO(1000), MILILITRO(1000), UNIDAD(1);

        final int factor;

        Unidad(int factor) {
            this.factor = factor;
        }
    }

    /**
     * @param precioHoy centavos per kg, l or unit today
     * @param paso      base units it is bought in (a 30-egg tray, a 250 g bag)
     */
    record Insumo(String nombre, Unidad unidad, long precioHoy, int mayorista, int paso) { }

    static final List<Insumo> INSUMOS = List.of(
            new Insumo("Tapas para empanadas", Unidad.UNIDAD, 17_000, ANDES, 24),
            new Insumo("Carne picada", Unidad.GRAMO, 950_000, RUFINO, 1000),
            new Insumo("Carne de nalga", Unidad.GRAMO, 1_250_000, RUFINO, 1000),
            new Insumo("Pechuga de pollo", Unidad.GRAMO, 680_000, RUFINO, 1000),
            new Insumo("Panceta ahumada", Unidad.GRAMO, 1_400_000, RUFINO, 500),
            new Insumo("Jamón cocido", Unidad.GRAMO, 1_100_000, PRADERA, 500),
            new Insumo("Queso muzzarella", Unidad.GRAMO, 850_000, PRADERA, 1000),
            new Insumo("Queso azul", Unidad.GRAMO, 1_600_000, PRADERA, 500),
            new Insumo("Leche", Unidad.MILILITRO, 140_000, PRADERA, 1000),
            new Insumo("Manteca", Unidad.GRAMO, 900_000, PRADERA, 500),
            new Insumo("Huevo", Unidad.UNIDAD, 25_000, QUINCHITO, 30),
            new Insumo("Cebolla", Unidad.GRAMO, 120_000, QUINCHITO, 1000),
            new Insumo("Morrón rojo", Unidad.GRAMO, 450_000, QUINCHITO, 500),
            new Insumo("Cebolla de verdeo", Unidad.GRAMO, 300_000, QUINCHITO, 500),
            new Insumo("Tomate", Unidad.GRAMO, 250_000, QUINCHITO, 1000),
            new Insumo("Albahaca", Unidad.GRAMO, 1_500_000, QUINCHITO, 100),
            new Insumo("Acelga", Unidad.GRAMO, 200_000, QUINCHITO, 1000),
            new Insumo("Choclo en grano", Unidad.GRAMO, 400_000, ANDES, 1000),
            new Insumo("Aceitunas verdes", Unidad.GRAMO, 700_000, ANDES, 500),
            new Insumo("Harina 000", Unidad.GRAMO, 110_000, ANDES, 1000),
            new Insumo("Aceite de girasol", Unidad.MILILITRO, 280_000, ANDES, 1000),
            new Insumo("Comino molido", Unidad.GRAMO, 2_500_000, ANDES, 250),
            new Insumo("Pimentón dulce", Unidad.GRAMO, 1_800_000, ANDES, 250),
            new Insumo("Ají molido", Unidad.GRAMO, 2_000_000, ANDES, 250));

    /** Raw quantity of a supply in its base unit (g, ml, u) for the whole recipe. */
    record Ingrediente(String insumo, int cantidad) { }

    /**
     * @param especial its tarifa is Especial instead of Común
     * @param peso     how often it is ordered, relative to the others
     */
    record Producto(String nombre, String corto, boolean especial, int peso, int rinde, List<Ingrediente> receta) { }

    static final List<Producto> PRODUCTOS = List.of(
            new Producto("Carne suave", "Carne", false, 22, 48, List.of(
                    new Ingrediente("Tapas para empanadas", 48), new Ingrediente("Carne picada", 2500),
                    new Ingrediente("Cebolla", 1500), new Ingrediente("Huevo", 4),
                    new Ingrediente("Aceitunas verdes", 200), new Ingrediente("Comino molido", 10),
                    new Ingrediente("Pimentón dulce", 15), new Ingrediente("Aceite de girasol", 100))),
            new Producto("Carne picante", "Picante", false, 8, 48, List.of(
                    new Ingrediente("Tapas para empanadas", 48), new Ingrediente("Carne picada", 2500),
                    new Ingrediente("Cebolla", 1500), new Ingrediente("Morrón rojo", 300),
                    new Ingrediente("Ají molido", 20), new Ingrediente("Pimentón dulce", 15),
                    new Ingrediente("Comino molido", 10), new Ingrediente("Aceite de girasol", 100))),
            new Producto("Pollo", "Pollo", false, 14, 48, List.of(
                    new Ingrediente("Tapas para empanadas", 48), new Ingrediente("Pechuga de pollo", 2500),
                    new Ingrediente("Cebolla", 1200), new Ingrediente("Morrón rojo", 400),
                    new Ingrediente("Cebolla de verdeo", 200), new Ingrediente("Pimentón dulce", 10),
                    new Ingrediente("Aceite de girasol", 100))),
            new Producto("Jamón y queso", "JyQ", false, 16, 48, List.of(
                    new Ingrediente("Tapas para empanadas", 48), new Ingrediente("Jamón cocido", 1500),
                    new Ingrediente("Queso muzzarella", 1800))),
            new Producto("Humita", "Humita", false, 10, 48, List.of(
                    new Ingrediente("Tapas para empanadas", 48), new Ingrediente("Choclo en grano", 2000),
                    new Ingrediente("Leche", 800), new Ingrediente("Harina 000", 80),
                    new Ingrediente("Manteca", 100), new Ingrediente("Cebolla", 600),
                    new Ingrediente("Queso muzzarella", 600))),
            new Producto("Caprese", "Caprese", false, 8, 48, List.of(
                    new Ingrediente("Tapas para empanadas", 48), new Ingrediente("Queso muzzarella", 2000),
                    new Ingrediente("Tomate", 1500), new Ingrediente("Albahaca", 60))),
            new Producto("Verdura", "Verdura", false, 6, 48, List.of(
                    new Ingrediente("Tapas para empanadas", 48), new Ingrediente("Acelga", 2500),
                    new Ingrediente("Cebolla", 800), new Ingrediente("Leche", 500),
                    new Ingrediente("Harina 000", 50), new Ingrediente("Manteca", 60),
                    new Ingrediente("Queso muzzarella", 800), new Ingrediente("Huevo", 3))),
            new Producto("Carne cortada a cuchillo", "Cuchillo", true, 10, 40, List.of(
                    new Ingrediente("Tapas para empanadas", 40), new Ingrediente("Carne de nalga", 3000),
                    new Ingrediente("Cebolla", 1500), new Ingrediente("Huevo", 4),
                    new Ingrediente("Aceitunas verdes", 200), new Ingrediente("Comino molido", 10),
                    new Ingrediente("Pimentón dulce", 15), new Ingrediente("Aceite de girasol", 100))),
            new Producto("Queso azul y panceta", "Queso azul", true, 6, 36, List.of(
                    new Ingrediente("Tapas para empanadas", 36), new Ingrediente("Queso azul", 1500),
                    new Ingrediente("Queso muzzarella", 1000), new Ingrediente("Panceta ahumada", 600),
                    new Ingrediente("Cebolla", 500))));

    /** Unit prices in centavos. Común is seeded by V14 without a price; Especial is created. */
    static final long PRECIO_COMUN = 190_000;
    static final String ESPECIAL = "Especial";
    static final long PRECIO_ESPECIAL = 240_000;

    record Combo(String nombre, int cantidad, long precio, boolean admiteEspecial) { }

    static final Combo DOCENA = new Combo("Docena", 12, 2_000_000, false);
    static final Combo MEDIA_DOCENA = new Combo("Media docena", 6, 1_050_000, false);
    static final Combo SURTIDA = new Combo("Docena surtida", 12, 2_450_000, true);
    static final List<Combo> COMBOS = List.of(DOCENA, MEDIA_DOCENA, SURTIDA);

    /** @param mesesAtras the amount applies from the 1st of the month this many months ago */
    record Monto(int mesesAtras, long centavos) { }

    record CostoFijo(String concepto, String categoria, String frecuencia, List<Monto> montos) { }

    static final List<CostoFijo> COSTOS_FIJOS = List.of(
            new CostoFijo("Alquiler del local", "ALQUILER", "MENSUAL",
                    List.of(new Monto(4, 65_000_000), new Monto(1, 72_000_000))),
            new CostoFijo("Luz", "SERVICIOS", "BIMESTRAL", List.of(new Monto(4, 9_500_000), new Monto(2, 11_800_000))),
            new CostoFijo("Gas", "SERVICIOS", "MENSUAL", List.of(new Monto(4, 3_800_000), new Monto(1, 4_500_000))),
            new CostoFijo("Internet y teléfono", "SERVICIOS", "MENSUAL", List.of(new Monto(4, 2_800_000))),
            new CostoFijo("Sueldo Marta (cocina)", "SUELDOS", "QUINCENAL",
                    List.of(new Monto(4, 38_000_000), new Monto(2, 42_000_000))),
            new CostoFijo("Sueldo Julián (mostrador)", "SUELDOS", "SEMANAL",
                    List.of(new Monto(4, 15_000_000), new Monto(2, 16_500_000))),
            new CostoFijo("Monotributo", "IMPUESTOS", "MENSUAL", List.of(new Monto(4, 6_200_000), new Monto(0, 6_900_000))),
            new CostoFijo("Publicidad en redes", "PUBLICIDAD", "MENSUAL", List.of(new Monto(2, 4_000_000))));

    /** @param dia 1 = lunes … 7 = domingo */
    record Intervalo(int dia, LocalTime desde, LocalTime hasta) { }

    /** Thursday to Sunday; lunch too on the weekend. */
    static final List<Intervalo> JORNADA = List.of(
            new Intervalo(4, LocalTime.of(19, 30), LocalTime.of(23, 0)),
            new Intervalo(5, LocalTime.of(19, 0), LocalTime.of(23, 30)),
            new Intervalo(6, LocalTime.of(12, 0), LocalTime.of(14, 30)),
            new Intervalo(6, LocalTime.of(19, 0), LocalTime.of(23, 30)),
            new Intervalo(7, LocalTime.of(12, 0), LocalTime.of(14, 30)),
            new Intervalo(7, LocalTime.of(19, 30), LocalTime.of(23, 0)));

    /** First names for some orders; no phone numbers on purpose. */
    static final List<String> CLIENTES = List.of("Laura", "Martín", "Sofía G.", "Diego", "Carla", "Pablo R.", "Lucía",
            "Nicolás", "Valeria", "Tomás", "Ana M.", "Federico", "Paula", "Gustavo", "Romina", "Hernán", "Mónica",
            "Ezequiel", "Florencia", "Raúl");
}
