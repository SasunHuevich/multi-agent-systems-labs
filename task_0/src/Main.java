import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.core.Runtime;
import jade.wrapper.AgentContainer;
import jade.wrapper.AgentController;

public class Main {
    public static void main(String[] args) {

        try {
            // Получаем экземпляр Runtime JADE
            Runtime rt = Runtime.instance();

            // Создаем профиль по умолчанию
            Profile p = new ProfileImpl();

            // Устанавливаем параметр, который активирует GUI (RMA)
            p.setParameter(Profile.GUI, "true");

            // Создаем и запускаем главный контейнер
            AgentContainer mainContainer = rt.createMainContainer(p);

            System.out.println("Главный контейнер JADE запущен. GUI должен открыться.");

            AgentController task0agent = mainContainer.createNewAgent(
                "Task0Agent",
                "Task0Agent",
                new Object[0]
            );

            task0agent.start();

        } catch (Exception e) {
            e.printStackTrace();
        }
        
    }
}