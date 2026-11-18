package com.sanmartin.empanadas_backend.stock.internal.application;

import com.sanmartin.empanadas_backend.stock.internal.domain.Stock;
import com.sanmartin.empanadas_backend.stock.internal.domain.TipoItem;
import com.sanmartin.empanadas_backend.stock.internal.infrastructure.persistence.StockRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The only way the use cases get a {@link Stock} to change. It owns the global lock order, so no
 * caller can break it: every PRODUCTO row first, then every INSUMO row, ids ascending. Two
 * transactions then never wait for each other in a circle (no deadlock).
 */
@Component
@RequiredArgsConstructor
class BloqueoDeStock {

    private final StockRepository stocks;

    /** The stocks of one change, locked until its transaction ends; keyed by item id. */
    record Bloqueados(Map<Long, Stock> productos, Map<Long, Stock> insumos) {

        Stock de(TipoItem tipo, Long itemId) {
            return (tipo == TipoItem.PRODUCTO ? productos : insumos).get(itemId);
        }
    }

    /** Must run inside the caller's transaction (the locks last until it ends). */
    Bloqueados bloquear(Collection<Long> productos, Collection<Long> insumos) {
        Map<Long, Stock> deProductos = bloquear(TipoItem.PRODUCTO, productos);
        Map<Long, Stock> deInsumos = bloquear(TipoItem.INSUMO, insumos);
        return new Bloqueados(deProductos, deInsumos);
    }

    Map<Long, Stock> bloquearInsumos(Collection<Long> insumos) {
        return bloquear(Set.of(), insumos).insumos();
    }

    /** Creates the missing rows at 0, then locks them all, in id order. */
    private Map<Long, Stock> bloquear(TipoItem tipo, Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        Set<Long> ordenados = new TreeSet<>(ids);
        ordenados.forEach(id -> stocks.createIfMissing(tipo.name(), id));
        return stocks.lockByIds(tipo, ordenados).stream()
                .collect(Collectors.toMap(s -> s.getItem().getItemId(), Function.identity()));
    }
}
