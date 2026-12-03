package cl.pedidos360.productos;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ProductoDataLoader {
    @Bean
    CommandLineRunner cargarProductos(ProductoRepository repository) {
        return args -> {
            for (var product : List.of(
                    producto("Notebook Lenovo ThinkPad", "Computacion", 749990, 12),
                    producto("Monitor Samsung 27", "Perifericos", 189990, 18),
                    producto("Mouse Logitech MX", "Perifericos", 69990, 30),
                    producto("Teclado mecanico compacto", "Perifericos", 49990, 25),
                    producto("Audifonos USB con microfono", "Audio", 32990, 22),
                    producto("SSD externo 1 TB", "Almacenamiento", 79990, 16),
                    producto("Hub USB-C de 7 puertos", "Computacion", 34990, 20),
                    producto("Webcam Full HD", "Perifericos", 38990, 18),
                    producto("Mochila para notebook 15 pulgadas", "Accesorios", 29990, 24))) {
                if (!repository.existsByNombreIgnoreCase(product.getNombre())) repository.save(product);
            }
        };
    }

    private static Producto producto(String nombre, String categoria, int precio, int stock) {
        return new Producto(nombre, categoria, BigDecimal.valueOf(precio), stock);
    }
}
