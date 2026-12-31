package tungnn.tutor.java.core.sample.foundation;

import java.util.List;
import tungnn.tutor.java.foundation.collection.CollectionUtils;

public class CollectionUtilsSample {

    private record Employee(int id, String name, String department) {}

    static void main(String[] args) {
        List<Employee> employees = List.of(
                new Employee(1, "Ann", "Sales"), new Employee(2, "Bob", "Shipping"), new Employee(3, "Carl", "Sales"));

        System.out.println("Group by department: " + CollectionUtils.groupBy(employees, Employee::department));
        System.out.println("Partition by odd id: " + CollectionUtils.partition(employees, e -> e.id() % 2 == 1));
        System.out.println("Distinct by department: " + CollectionUtils.distinctBy(employees, Employee::department));
        System.out.println("By id: " + CollectionUtils.toMap(employees, Employee::id));
        System.out.println("First: " + CollectionUtils.first(employees));

        List<Integer> left = List.of(1, 2, 3);
        List<Integer> right = List.of(3, 4);
        System.out.println("Union: " + CollectionUtils.union(left, right));
        System.out.println("Intersection: " + CollectionUtils.intersection(left, right));
        System.out.println("Difference: " + CollectionUtils.difference(left, right));
        System.out.println("Flatten: " + CollectionUtils.flatten(List.of(left, right)));
    }
}
