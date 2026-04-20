import com.optimizer.model.*;
import com.optimizer.optimizer.DeliveryOptimizer;

import java.util.*;

public class Main {

    public static void main(String[] args) {

        List<Warehouse> warehouses = Arrays.asList(
                new Warehouse(1, 2, 3, 20),
                new Warehouse(2, 5, 6, 15),
                new Warehouse(3, 8, 2, 25)
        );

        List<Customer> customers = Arrays.asList(
                new Customer(1, 3, 4, 10),
                new Customer(2, 7, 8, 18),
                new Customer(3, 6, 1, 12)
        );

        DeliveryOptimizer optimizer = new DeliveryOptimizer();
        optimizer.optimize(warehouses, customers);
    }
}