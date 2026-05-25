package es.us.dad.vertx.service;

import es.us.dad.vertx.models.WineCellarProcessingResult;
import es.us.dad.vertx.models.WineCellarReading;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WineCellarServiceTest {

    private static final long T0 = 1_000_000L;
    private static final long ONE_HOUR = 3_600_000L;

    @Test
    void primeraLecturaNoCalculaGradiente() {
        printTest("primeraLecturaNoCalculaGradiente: comprueba que la primera lectura se guarda sin calcular gradiente");
        WineCellarService service = new WineCellarService();

        WineCellarProcessingResult result = service.processReading(reading("home01", "temp01", 20.0, T0));

        assertFalse(result.isGradientCalculated());
        assertFalse(result.isShouldCool());
        assertFalse(result.isStateChanged());
        assertEquals(20.0, service.getLastReading("home01", "temp01").getTemperature(), 0.001);
    }

    @Test
    void segundaLecturaCalculaGradiente() {
        printTest("segundaLecturaCalculaGradiente: comprueba el calculo del gradiente entre dos lecturas validas");
        WineCellarService service = new WineCellarService();
        service.processReading(reading("home01", "temp01", 20.0, T0));

        WineCellarProcessingResult result = service.processReading(reading("home01", "temp01", 22.0, T0 + ONE_HOUR));

        assertTrue(result.isGradientCalculated());
        assertEquals(2.0, result.getGradient(), 0.001);
        assertEquals(2.0, service.getCurrentGradient("home01", "temp01"), 0.001);
    }

    @Test
    void gradientePositivoAltoActivaCooler() {
        printTest("gradientePositivoAltoActivaCooler: comprueba que una subida rapida activa el cooler");
        WineCellarService service = new WineCellarService();
        service.processReading(reading("home01", "temp01", 20.0, T0));

        WineCellarProcessingResult result = service.processReading(reading("home01", "temp01", 22.0, T0 + ONE_HOUR));

        assertTrue(result.isShouldCool());
        assertTrue(result.isStateChanged());
        assertTrue(service.isCoolerActive("home01"));
    }

    @Test
    void gradienteNegativoNoActivaCooler() {
        printTest("gradienteNegativoNoActivaCooler: comprueba que una bajada de temperatura no activa el cooler");
        WineCellarService service = new WineCellarService();
        service.processReading(reading("home01", "temp01", 22.0, T0));

        WineCellarProcessingResult result = service.processReading(reading("home01", "temp01", 20.0, T0 + ONE_HOUR));

        assertTrue(result.isGradientCalculated());
        assertEquals(-2.0, result.getGradient(), 0.001);
        assertFalse(result.isShouldCool());
        assertFalse(service.isCoolerActive("home01"));
    }

    @Test
    void multiTenancyNoMezclaHomes() {
        printTest("multiTenancyNoMezclaHomes: comprueba que home01 y home02 mantienen estados separados");
        WineCellarService service = new WineCellarService();
        service.processReading(reading("home01", "temp01", 20.0, T0));
        service.processReading(reading("home01", "temp01", 22.0, T0 + ONE_HOUR));
        service.processReading(reading("home02", "temp01", 18.0, T0));
        service.processReading(reading("home02", "temp01", 18.5, T0 + ONE_HOUR));

        assertTrue(service.isCoolerActive("home01"));
        assertFalse(service.isCoolerActive("home02"));
        assertEquals(2.0, service.getCurrentGradient("home01", "temp01"), 0.001);
        assertEquals(0.5, service.getCurrentGradient("home02", "temp01"), 0.001);
    }

    @Test
    void limitePersonalizadoPorHome() {
        printTest("limitePersonalizadoPorHome: comprueba limites distintos por vivienda");
        WineCellarService service = new WineCellarService();
        service.setGradientLimit("home01", 3.0);
        service.processReading(reading("home01", "temp01", 20.0, T0));
        service.processReading(reading("home02", "temp01", 20.0, T0));

        WineCellarProcessingResult home01Result = service.processReading(reading("home01", "temp01", 22.0, T0 + ONE_HOUR));
        WineCellarProcessingResult home02Result = service.processReading(reading("home02", "temp01", 22.0, T0 + ONE_HOUR));

        assertFalse(home01Result.isShouldCool());
        assertTrue(home02Result.isShouldCool());
        assertEquals(3.0, service.getGradientLimit("home01"), 0.001);
        assertEquals(1.5, service.getGradientLimit("home02"), 0.001);
    }

    @Test
    void histeresisMantieneCoolerEncendidoHastaRecovery() {
        printTest("histeresisMantieneCoolerEncendidoHastaRecovery: comprueba que la histeresis evita apagar demasiado pronto");
        WineCellarService service = new WineCellarService();
        service.processReading(reading("home01", "temp01", 20.0, T0));
        service.processReading(reading("home01", "temp01", 22.0, T0 + ONE_HOUR));

        WineCellarProcessingResult maintained = service.processReading(reading("home01", "temp01", 23.2, T0 + 2 * ONE_HOUR));
        WineCellarProcessingResult recovered = service.processReading(reading("home01", "temp01", 24.0, T0 + 3 * ONE_HOUR));

        assertTrue(maintained.isShouldCool());
        assertFalse(maintained.isStateChanged());
        assertFalse(recovered.isShouldCool());
        assertTrue(recovered.isStateChanged());
    }

    @Test
    void ventanaTemporalMinimaEvitaCalculo() {
        printTest("ventanaTemporalMinimaEvitaCalculo: comprueba que no se calcula gradiente si las lecturas llegan demasiado juntas");
        WineCellarService service = new WineCellarService();
        service.processReading(reading("home01", "temp01", 20.0, T0));

        WineCellarProcessingResult result = service.processReading(reading("home01", "temp01", 25.0, T0 + 5_000));

        assertFalse(result.isGradientCalculated());
        assertFalse(result.isStateChanged());
        assertEquals(20.0, service.getLastReading("home01", "temp01").getTemperature(), 0.001);
    }

    private WineCellarReading reading(String homeId, String sensorId, double temperature, long timestamp) {
        return new WineCellarReading(homeId, sensorId, temperature, 65.0, timestamp);
    }

    private void printTest(String message) {
        System.out.println();
        System.out.println("[TEST] " + message);
    }
}
