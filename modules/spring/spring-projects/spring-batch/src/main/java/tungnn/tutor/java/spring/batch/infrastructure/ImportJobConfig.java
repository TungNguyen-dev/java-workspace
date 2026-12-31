package tungnn.tutor.java.spring.batch.infrastructure;

import java.util.Locale;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.listener.JobExecutionListener;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.batch.infrastructure.item.database.JdbcBatchItemWriter;
import org.springframework.batch.infrastructure.item.database.builder.JdbcBatchItemWriterBuilder;
import org.springframework.batch.infrastructure.item.file.FlatFileItemReader;
import org.springframework.batch.infrastructure.item.file.FlatFileParseException;
import org.springframework.batch.infrastructure.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.transaction.PlatformTransactionManager;
import tungnn.tutor.java.spring.batch.domain.Person;

@Configuration
public class ImportJobConfig {

    private static final Logger log = LoggerFactory.getLogger(ImportJobConfig.class);

    @Bean
    public FlatFileItemReader<Person> personReader() {
        return new FlatFileItemReaderBuilder<Person>()
                .name("personReader")
                .resource(new ClassPathResource("people.csv"))
                .linesToSkip(1)
                .delimited()
                .names("name", "age")
                .fieldSetMapper(fields -> new Person(fields.readString("name"), fields.readInt("age")))
                .build();
    }

    @Bean
    public ItemProcessor<Person, Person> personProcessor() {
        // Returning null filters the item out of the chunk.
        return person -> person.age() < 18 ? null : new Person(person.name().toUpperCase(Locale.ROOT), person.age());
    }

    @Bean
    public JdbcBatchItemWriter<Person> personWriter(DataSource dataSource) {
        return new JdbcBatchItemWriterBuilder<Person>()
                .dataSource(dataSource)
                .sql("insert into person (name, age) values (?, ?)")
                .itemPreparedStatementSetter((person, statement) -> {
                    statement.setString(1, person.name());
                    statement.setInt(2, person.age());
                })
                .build();
    }

    @Bean
    public Step importStep(
            JobRepository jobRepository,
            PlatformTransactionManager transactionManager,
            FlatFileItemReader<Person> reader,
            ItemProcessor<Person, Person> processor,
            JdbcBatchItemWriter<Person> writer) {
        return new StepBuilder("importStep", jobRepository)
                .<Person, Person>chunk(2)
                .transactionManager(transactionManager)
                .reader(reader)
                .processor(processor)
                .writer(writer)
                .faultTolerant()
                .skip(FlatFileParseException.class)
                .skipLimit(5)
                .build();
    }

    @Bean
    public Job importJob(JobRepository jobRepository, Step importStep) {
        return new JobBuilder("importJob", jobRepository)
                .listener(new JobExecutionListener() {
                    @Override
                    public void afterJob(JobExecution execution) {
                        log.info("Job finished with status {}", execution.getStatus());
                    }
                })
                .start(importStep)
                .build();
    }
}
