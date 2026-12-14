package com.ssafy.bangboda.batch;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
// batch.house.run=true 일 때만 이 클래스를 만들어라. false면 없는 셈 → 배치 안 돌음
@ConditionalOnProperty(name = "batch.house.run", havingValue = "true")
// ApplicationRunner = "서버가 다 켜진 직후에 run()을 한 번 실행해 줘"라는 스프링 약속
public class HouseImportRunner implements ApplicationRunner {

	private final JobOperator jobOperator; // Job 실행 담당 (스프링이 자동으로 줌)
	private final Job houseImportJob;      // 6-2에서 만든 Job (이름이 같아서 그걸 받아 옴)

	@Override
	public void run(ApplicationArguments args) throws Exception {
		// Spring Batch는 "같은 파라미터로 이미 성공한 Job"은 다시 안 돌려요 (두 번 실행 방지 기능)
		// 그래서 매번 다른 값(지금 시각)을 붙여서 "이건 새 실행이야"라고 알려 줌
		jobOperator.start(houseImportJob, new JobParametersBuilder()
				.addLong("runAt", System.currentTimeMillis())
				.toJobParameters());
	}
}