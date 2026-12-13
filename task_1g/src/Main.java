import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.core.Runtime;
import jade.wrapper.AgentContainer;
import jade.wrapper.AgentController;

public class Main {
    public static void main(String[] args) {
        try {
            Runtime rt = Runtime.instance();
            Profile p = new ProfileImpl();
            p.setParameter(Profile.GUI, "true");

            AgentContainer mainContainer = rt.createMainContainer(p);

            String[] calcNames = {"calc1", "calc2", "calc3"};
            for (String name : calcNames) {
                AgentController calc = mainContainer.createNewAgent(name, "Task1gCalculatorAgent", new Object[0]);
                calc.start();
            }

            AgentController coordinator1 = mainContainer.createNewAgent("coordinator1", "Task1gCoordinatorAgent", new Object[0]);
            coordinator1.start();

            AgentController coordinator2 = mainContainer.createNewAgent("coordinator2", "Task1gCoordinatorAgent", new Object[0]);
            coordinator2.start();

            AgentController customer = mainContainer.createNewAgent("customer", "Task1gCustomerAgent",
                    new Object[]{"coordinator1", "coordinator2"});
            customer.start();

            System.out.println("Все агенты запущены.");
            System.out.println("Заказчик будет отправлять два запроса двум координаторам каждые 10 секунд.");
            System.out.println("Вычислители обрабатывают все запросы в отдельных потоках.");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
