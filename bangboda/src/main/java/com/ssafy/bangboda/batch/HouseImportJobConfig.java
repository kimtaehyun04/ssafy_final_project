package com.ssafy.bangboda.batch;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.batch.infrastructure.item.support.ListItemReader;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

import com.ssafy.bangboda.client.MolitRentClient;
import com.ssafy.bangboda.client.MolitRentClient.RentDeal;
import com.ssafy.bangboda.dao.HouseDao;
import com.ssafy.bangboda.model.House;

@Configuration // 설계도 파일이라는 표시. 안의 @Bean들을 스프링이 만들어서 보관해 둠
public class HouseImportJobConfig {

	// 남길 동네 목록. 한글이라 properties에 못 둬서 여기 둠
	private static final List<String> TARGET_DONGS = List.of("역삼동");

	// ===== 1. Job: 공장 전체 작업 =====
	@Bean
	public Job houseImportJob(JobRepository jobRepository, Step houseImportStep) {
		// jobRepository = 작업 일지 담당 (언제 돌았고 몇 건 했는지 DB에 기록). 스프링이 알아서 줌
		return new JobBuilder("houseImportJob", jobRepository) // 작업 이름
				.start(houseImportStep)                          // 2번 라인을 돌려라
				.build();
	}

	// ===== 2. Step: 라인 하나 (입고 → 포장 → 출고) =====
	@Bean
	public Step houseImportStep(JobRepository jobRepository,
			PlatformTransactionManager transactionManager, // DB 저장 확정 담당. 스프링이 알아서 줌
			ListItemReader<RentDeal> rentDealReader,       // 입고 담당 (아래 3번)
			HouseItemProcessor processor,                  // 포장 담당 (6-1에서 만든 것)
			ItemWriter<House> houseWriter) {               // 출고 담당 (아래 4번)
		return new StepBuilder("houseImportStep", jobRepository)
				.<RentDeal, House>chunk(100)            // RentDeal이 들어와서 House로 나감, 100개씩
				.transactionManager(transactionManager) // 100개 출고마다 DB에 확정
				.reader(rentDealReader)                 // 입고
				.processor(processor)                   // 포장
				.writer(houseWriter)                    // 출고
				.build();
	}

	// ===== 3. Reader: 입고 담당 =====
	// @StepScope = 라인이 실제로 돌 때만 이 메서드를 실행
	//   (없으면 서버 켤 때마다 국토부를 불러 버림)
	@Bean
	@StepScope
	public ListItemReader<RentDeal> rentDealReader(MolitRentClient molit,  // 4단계 국토부 클래스
			@Value("${batch.house.sgg-code}") String sggCode,              // properties: 11680
			@Value("${batch.house.months}") int months) {                   // properties: 3
		List<RentDeal> all = new ArrayList<>(); // 받은 거래 모을 바구니
		YearMonth now = YearMonth.now();        // 이번 달

		// 유형 3개를 돌면서
		for (String type : List.of("ROW_HOUSE", "MULTI_HOUSE", "OFFICETEL")) {
			// 지난달부터 3개월 (11월, 10월, 9월)
			for (int i = 1; i <= months; i++) {
				String ym = now.minusMonths(i).format(DateTimeFormatter.ofPattern("yyyyMM")); // "202611"
				// 국토부 부르기 → 강남구 거래 전부 → 그중 역삼동만 바구니에
				for (RentDeal d : molit.fetch(type, sggCode, ym)) {
					if (TARGET_DONGS.contains(d.dong())) {
						all.add(d);
					}
				}
			}
		}
		// 몇 건 받았는지 콘솔에 표시 (0건이면 키나 코드 문제)
		System.out.println("[매물 배치] 역삼동 거래 " + all.size() + "건 받음");

		// 바구니를 "한 건씩 꺼내 주는 입고대"로 만들어서 넘김
		return new ListItemReader<>(all);
	}

	// ===== 4. Writer: 출고 담당 =====
	@Bean
	public ItemWriter<House> houseWriter(HouseDao houseDao) { // 3단계 DAO
		// chunk = 포장 끝난 House 100개 묶음. 하나씩 DB에 넣음
		return chunk -> {
			for (House h : chunk) {
				houseDao.insertIgnore(h); // 중복이면 조용히 건너뜀
			}
		};
	}
}