package ca.bradj.questown.jobs.special;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FoodValuesTest {

    @ParameterizedTest(name = "food={0} halfMeal={1} fills {2}")
    @CsvSource({
            "true, false, 1.0",
            "true, true, 0.5",
            "false, true, 0.5",
            "false, false, 0.0",
    })
    void fillOf_givesEachFoodItsOwnShareOfFullHunger(
            boolean food,
            boolean halfMeal,
            float expected
    ) {
        Assertions.assertEquals(expected, FoodValues.fillOf(food, halfMeal));
    }
}
