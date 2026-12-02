package de.kirchrath.andy.ask.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.core.task.SimpleAsyncTaskExecutor;

@Configuration(proxyBeanMethods = false)
public class AskConfig {

    /** Runs the questions: one virtual thread each, since a question mostly waits for the model. */
    @Bean
    AsyncTaskExecutor askExecutor() {
        var executor = new SimpleAsyncTaskExecutor("ask-");
        executor.setVirtualThreads(true);
        return executor;
    }
}
