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
                AgentController calc = mainContainer.createNewAgent(name, "Task1bCalculatorAgent", new Object[0]);
                calc.start();
            }

            AgentController coordinator = mainContainer.createNewAgent("coordinator", "Task1bCoordinatorAgent", new Object[0]);
            coordinator.start();

            System.out.println("Все агенты запущены. Координатор ищет вычислителей в DF.");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}